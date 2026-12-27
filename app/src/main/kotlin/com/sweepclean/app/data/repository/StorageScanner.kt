package com.sweepclean.app.data.repository

import android.content.ContentUris
import android.content.Context
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import com.sweepclean.app.data.model.CategorySummary
import com.sweepclean.app.data.model.DuplicateGroup
import com.sweepclean.app.data.model.FileCategory
import com.sweepclean.app.data.model.StorageFile
import com.sweepclean.app.data.model.StorageStats
import com.sweepclean.app.data.model.TreeNode
import com.sweepclean.app.data.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest

data class FullScanResult(
    val stats: StorageStats,
    val allFiles: List<StorageFile>,
    val rootTree: TreeNode,
    val duplicateGroups: List<DuplicateGroup>,
    val emptyFolders: List<String>
)

class StorageScanner(private val context: Context) {

    suspend fun scanAll(): FullScanResult = withContext(Dispatchers.IO) {
        val (totalBytes, freeBytes) = readStorageSpace()
        val usedBytes = (totalBytes - freeBytes).coerceAtLeast(0L)
        val hasAllFiles = FormatUtils.hasAllFilesAccess()

        val allFiles = mutableListOf<StorageFile>()
        val emptyFolders = mutableListOf<String>()
        val rootTree: TreeNode

        if (hasAllFiles) {
            val rootDir = Environment.getExternalStorageDirectory()
            rootTree = scanDirectoryRecursive(rootDir, depth = 0, maxDepth = 6, collector = allFiles, emptyFolders = emptyFolders)
        } else {
            // Graceful fallback: index all accessible files via MediaStore & synthesize virtual folder tree
            val mediaFiles = queryMediaStoreFiles()
            allFiles.addAll(mediaFiles)
            rootTree = buildVirtualTreeFromFiles(mediaFiles)
        }

        val duplicateGroups = findDuplicateGroups(allFiles)

        val stats = computeStats(
            totalBytes = totalBytes,
            usedBytes = usedBytes,
            freeBytes = freeBytes,
            files = allFiles,
            duplicateGroups = duplicateGroups,
            emptyFoldersCount = emptyFolders.size,
            isPartial = !hasAllFiles
        )

        FullScanResult(
            stats = stats,
            allFiles = allFiles.sortedByDescending { it.sizeBytes },
            rootTree = rootTree,
            duplicateGroups = duplicateGroups,
            emptyFolders = emptyFolders
        )
    }

    private fun readStorageSpace(): Pair<Long, Long> {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.totalBytes
            val free = stat.availableBytes
            total to free
        } catch (_: Exception) {
            0L to 0L
        }
    }

    private fun scanDirectoryRecursive(
        dir: File,
        depth: Int,
        maxDepth: Int,
        collector: MutableList<StorageFile>,
        emptyFolders: MutableList<String>
    ): TreeNode {
        val children = try {
            dir.listFiles()
        } catch (_: SecurityException) {
            null
        } ?: emptyArray()

        if (depth > 0 && children.isEmpty() && !dir.name.startsWith(".") && !dir.absolutePath.contains("/Android/")) {
            emptyFolders += dir.absolutePath
        }

        val childNodes = mutableListOf<TreeNode>()
        var totalSize = 0L
        var totalFiles = 0

        for (child in children) {
            // Skip unreadable Android/data & obb folders cleanly
            val name = child.name
            if (name == "." || name == "..") continue

            if (child.isDirectory) {
                if (depth < maxDepth) {
                    val subNode = scanDirectoryRecursive(child, depth + 1, maxDepth, collector, emptyFolders)
                    if (subNode.sizeBytes > 0L || subNode.fileCount > 0) {
                        childNodes += subNode
                        totalSize += subNode.sizeBytes
                        totalFiles += subNode.fileCount
                    }
                } else {
                    val (dirSize, dirCount) = computeQuickDirSize(child)
                    if (dirSize > 0L) {
                        childNodes += TreeNode(
                            path = child.absolutePath,
                            name = name,
                            isDirectory = true,
                            sizeBytes = dirSize,
                            lastModifiedMs = child.lastModified(),
                            fileCount = dirCount
                        )
                        totalSize += dirSize
                        totalFiles += dirCount
                    }
                }
            } else if (child.isFile) {
                val len = child.length()
                val mod = child.lastModified()
                val cat = FileCategory.fromFileName(name)
                collector += StorageFile(
                    id = child.absolutePath,
                    name = name,
                    path = child.absolutePath,
                    sizeBytes = len,
                    lastModifiedMs = mod,
                    category = cat
                )
                childNodes += TreeNode(
                    path = child.absolutePath,
                    name = name,
                    isDirectory = false,
                    sizeBytes = len,
                    lastModifiedMs = mod,
                    fileCount = 1,
                    category = cat
                )
                totalSize += len
                totalFiles += 1
            }
        }

        val sortedChildren = childNodes.sortedByDescending { it.sizeBytes }
        return TreeNode(
            path = dir.absolutePath,
            name = if (depth == 0) "Internal Storage" else dir.name,
            isDirectory = true,
            sizeBytes = totalSize,
            lastModifiedMs = dir.lastModified(),
            fileCount = totalFiles,
            children = sortedChildren
        )
    }

    private fun computeQuickDirSize(dir: File): Pair<Long, Int> {
        var size = 0L
        var count = 0
        val stack = ArrayDeque<File>()
        stack.add(dir)
        while (stack.isNotEmpty()) {
            val current = stack.removeLast()
            val files = try {
                current.listFiles()
            } catch (_: Exception) {
                null
            } ?: continue
            for (f in files) {
                if (f.isDirectory) {
                    stack.add(f)
                } else {
                    size += f.length()
                    count += 1
                }
            }
        }
        return size to count
    }

    private fun queryMediaStoreFiles(): List<StorageFile> {
        val result = mutableListOf<StorageFile>()
        val uri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.DATA,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.MIME_TYPE
        )
        try {
            context.contentResolver.query(
                uri,
                projection,
                "${MediaStore.Files.FileColumns.SIZE} > 0",
                null,
                "${MediaStore.Files.FileColumns.SIZE} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATA)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val path = cursor.getString(dataCol) ?: continue
                    val name = cursor.getString(nameCol) ?: path.substringAfterLast('/')
                    val size = cursor.getLong(sizeCol)
                    val dateMs = cursor.getLong(dateCol) * 1000L
                    val mime = cursor.getString(mimeCol)
                    val contentUri = ContentUris.withAppendedId(uri, id).toString()

                    result += StorageFile(
                        id = path,
                        name = name,
                        path = path,
                        sizeBytes = size,
                        lastModifiedMs = dateMs,
                        category = FileCategory.fromFileName(name),
                        mediaStoreUri = contentUri,
                        mimeType = mime
                    )
                }
            }
        } catch (_: Exception) {
            // Permission not granted yet
        }
        return result
    }

    private fun buildVirtualTreeFromFiles(files: List<StorageFile>): TreeNode {
        val grouped = files.groupBy { file ->
            val parent = File(file.path).parentFile?.name
            if (parent.isNullOrBlank()) "Other" else parent
        }

        val folderNodes = grouped.map { (folderName, folderFiles) ->
            val fileNodes = folderFiles.map { f ->
                TreeNode(
                    path = f.path,
                    name = f.name,
                    isDirectory = false,
                    sizeBytes = f.sizeBytes,
                    lastModifiedMs = f.lastModifiedMs,
                    fileCount = 1,
                    category = f.category
                )
            }.sortedByDescending { it.sizeBytes }

            TreeNode(
                path = "/storage/emulated/0/$folderName",
                name = folderName,
                isDirectory = true,
                sizeBytes = folderFiles.sumOf { it.sizeBytes },
                lastModifiedMs = folderFiles.maxOfOrNull { it.lastModifiedMs } ?: 0L,
                fileCount = folderFiles.size,
                children = fileNodes
            )
        }.sortedByDescending { it.sizeBytes }

        return TreeNode(
            path = "/storage/emulated/0",
            name = "Media Storage",
            isDirectory = true,
            sizeBytes = folderNodes.sumOf { it.sizeBytes },
            lastModifiedMs = System.currentTimeMillis(),
            fileCount = files.size,
            children = folderNodes
        )
    }

    private fun findDuplicateGroups(files: List<StorageFile>): List<DuplicateGroup> {
        // Filter candidates >= 10 KB to avoid trivial empty/tiny config matches
        val bySize = files
            .filter { it.sizeBytes >= 10_240L }
            .groupBy { it.sizeBytes }
            .filterValues { it.size > 1 }

        val groups = mutableListOf<DuplicateGroup>()
        for ((size, sameSizeFiles) in bySize) {
            val hashed = sameSizeFiles
                .mapNotNull { file ->
                    val hash = quickPartialHash(file.path) ?: return@mapNotNull null
                    hash to file
                }
                .groupBy({ it.first }, { it.second })
                .filterValues { it.size > 1 }

            for ((hash, dupFiles) in hashed) {
                groups += DuplicateGroup(
                    hash = hash,
                    sizeBytes = size,
                    files = dupFiles.sortedByDescending { it.lastModifiedMs }
                )
            }
        }
        return groups.sortedByDescending { it.reclaimableBytes }
    }

    private fun quickPartialHash(path: String): String? {
        return try {
            val file = File(path)
            if (!file.exists() || !file.canRead()) return null
            val digest = MessageDigest.getInstance("MD5")
            val chunkSize = 64 * 1024
            val buffer = ByteArray(chunkSize)
            RandomAccessFile(file, "r").use { raf ->
                val len = raf.length()
                val firstRead = raf.read(buffer, 0, minOf(chunkSize.toLong(), len).toInt())
                if (firstRead > 0) digest.update(buffer, 0, firstRead)
                if (len > chunkSize * 2L) {
                    raf.seek(len - chunkSize)
                    val lastRead = raf.read(buffer, 0, chunkSize)
                    if (lastRead > 0) digest.update(buffer, 0, lastRead)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun deleteEmptyFolders(paths: List<String>): Int = withContext(Dispatchers.IO) {
        var deleted = 0
        paths.sortedByDescending { it.length }.forEach { path ->
            val dir = File(path)
            if (dir.exists() && dir.isDirectory && dir.listFiles().isNullOrEmpty()) {
                if (runCatching { dir.delete() }.getOrDefault(false)) {
                    deleted += 1
                }
            }
        }
        deleted
    }

    private fun computeStats(
        totalBytes: Long,
        usedBytes: Long,
        freeBytes: Long,
        files: List<StorageFile>,
        duplicateGroups: List<DuplicateGroup>,
        emptyFoldersCount: Int,
        isPartial: Boolean
    ): StorageStats {
        val byCat = files.groupBy { it.category }
        val summaries = FileCategory.statCategories.map { cat ->
            val list = byCat[cat].orEmpty()
            CategorySummary(
                category = cat,
                totalBytes = list.sumOf { it.sizeBytes },
                fileCount = list.size
            )
        }.sortedByDescending { it.totalBytes }

        val largeThreshold = 50L * 1024L * 1024L
        val largeFiles = files.filter { it.sizeBytes >= largeThreshold }
        val apks = byCat[FileCategory.APK].orEmpty()
        val pdfs = byCat[FileCategory.PDF].orEmpty()

        return StorageStats(
            totalBytes = totalBytes,
            usedBytes = usedBytes,
            freeBytes = freeBytes,
            categorySummaries = summaries,
            largeFilesCount = largeFiles.size,
            largeFilesBytes = largeFiles.sumOf { it.sizeBytes },
            apkCount = apks.size,
            apkBytes = apks.sumOf { it.sizeBytes },
            pdfCount = pdfs.size,
            pdfBytes = pdfs.sumOf { it.sizeBytes },
            duplicateGroupsCount = duplicateGroups.size,
            duplicateReclaimableBytes = duplicateGroups.sumOf { it.reclaimableBytes },
            emptyFoldersCount = emptyFoldersCount,
            scannedFileCount = files.size,
            isPartialMediaStoreScan = isPartial
        )
    }
}

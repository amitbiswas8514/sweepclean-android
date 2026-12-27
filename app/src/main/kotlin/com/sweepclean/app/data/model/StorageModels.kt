package com.sweepclean.app.data.model

import androidx.compose.ui.graphics.Color
import com.sweepclean.app.ui.theme.AmberWarn
import com.sweepclean.app.ui.theme.ElectricIndigo
import com.sweepclean.app.ui.theme.EmeraldKeep
import com.sweepclean.app.ui.theme.OrangeApk
import com.sweepclean.app.ui.theme.RoseDoc
import com.sweepclean.app.ui.theme.SkyBlue
import com.sweepclean.app.ui.theme.SlateArchive
import com.sweepclean.app.ui.theme.TealAudio
import com.sweepclean.app.ui.theme.VioletMedia

enum class FileCategory(
    val label: String,
    val color: Color,
    val extensions: Set<String> = emptySet()
) {
    ALL("All", ElectricIndigo),
    PDF("PDF", RoseDoc, setOf("pdf")),
    APK("APK", OrangeApk, setOf("apk", "apks", "xapk", "aab")),
    VIDEO("Videos", VioletMedia, setOf("mp4", "mkv", "avi", "mov", "webm", "3gp", "flv", "wmv", "m4v")),
    IMAGE("Images", SkyBlue, setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp", "svg", "dng")),
    AUDIO("Audio", TealAudio, setOf("mp3", "wav", "m4a", "flac", "ogg", "aac", "opus", "wma", "amr")),
    DOCS("Docs", Color(0xFF3B82F6), setOf("doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "rtf", "odt", "epub")),
    ARCHIVE("Archives", SlateArchive, setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz")),
    LARGE("Large >50MB", AmberWarn),
    OTHER("Other", Color(0xFF94A3B8));

    companion object {
        fun fromFileName(name: String): FileCategory {
            val ext = name.substringAfterLast('.', "").lowercase()
            if (ext.isEmpty()) return OTHER
            return entries.firstOrNull { it.extensions.contains(ext) } ?: OTHER
        }

        val browsableCategories: List<FileCategory> = listOf(
            PDF, APK, VIDEO, IMAGE, AUDIO, DOCS, ARCHIVE, LARGE, OTHER
        )

        val statCategories: List<FileCategory> = listOf(
            VIDEO, IMAGE, AUDIO, PDF, APK, DOCS, ARCHIVE, OTHER
        )
    }
}

enum class SortOption(val label: String) {
    SIZE_DESC("Largest"),
    SIZE_ASC("Smallest"),
    DATE_DESC("Newest"),
    DATE_ASC("Oldest"),
    NAME_ASC("Name A–Z")
}

enum class SwipeMediaType(val label: String) {
    PHOTO("Photos"),
    VIDEO("Videos"),
    AUDIO("Audio"),
    PDF("PDF")
}

data class SwipeItem(
    val id: String,
    val type: SwipeMediaType,
    val name: String,
    val path: String,
    val mediaStoreUri: String?,
    val folderName: String,
    val sizeBytes: Long,
    val dateMs: Long,
    val width: Int = 0,
    val height: Int = 0
) {
    val category: FileCategory
        get() = when (type) {
            SwipeMediaType.PHOTO -> FileCategory.IMAGE
            SwipeMediaType.VIDEO -> FileCategory.VIDEO
            SwipeMediaType.AUDIO -> FileCategory.AUDIO
            SwipeMediaType.PDF -> FileCategory.PDF
        }
}

data class StorageFile(
    val id: String,
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val category: FileCategory,
    val mediaStoreUri: String? = null,
    val mimeType: String? = null
) {
    val extension: String
        get() = name.substringAfterLast('.', "").uppercase()
}

data class TreeNode(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val fileCount: Int,
    val category: FileCategory = if (isDirectory) FileCategory.OTHER else FileCategory.fromFileName(name),
    val children: List<TreeNode> = emptyList()
)

data class TreemapItem(
    val node: TreeNode,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val color: Color
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

data class GalleryPhoto(
    val id: Long,
    val uriString: String,
    val name: String,
    val path: String,
    val bucketName: String,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateTakenMs: Long
)

data class BinItem(
    val id: String,
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val mediaStoreUri: String?,
    val isImage: Boolean,
    val category: FileCategory,
    val addedAtMs: Long = System.currentTimeMillis()
)

data class CategorySummary(
    val category: FileCategory,
    val totalBytes: Long,
    val fileCount: Int
)

data class DuplicateGroup(
    val hash: String,
    val sizeBytes: Long,
    val files: List<StorageFile>
) {
    val reclaimableBytes: Long
        get() = if (files.size > 1) sizeBytes * (files.size - 1) else 0L
}

data class StorageStats(
    val totalBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val freeBytes: Long = 0L,
    val categorySummaries: List<CategorySummary> = emptyList(),
    val largeFilesCount: Int = 0,
    val largeFilesBytes: Long = 0L,
    val apkCount: Int = 0,
    val apkBytes: Long = 0L,
    val pdfCount: Int = 0,
    val pdfBytes: Long = 0L,
    val duplicateGroupsCount: Int = 0,
    val duplicateReclaimableBytes: Long = 0L,
    val emptyFoldersCount: Int = 0,
    val scannedFileCount: Int = 0,
    val isPartialMediaStoreScan: Boolean = false
) {
    val usedRatio: Float
        get() = if (totalBytes > 0) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

val FolderTintColor = EmeraldKeep

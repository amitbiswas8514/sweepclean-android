package com.sweepclean.app.ui

import android.app.Application
import android.net.Uri
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sweepclean.app.data.model.BinItem
import com.sweepclean.app.data.model.DuplicateGroup
import com.sweepclean.app.data.model.FileCategory
import com.sweepclean.app.data.model.GalleryPhoto
import com.sweepclean.app.data.model.SortOption
import com.sweepclean.app.data.model.StorageFile
import com.sweepclean.app.data.model.StorageStats
import com.sweepclean.app.data.model.SwipeItem
import com.sweepclean.app.data.model.SwipeMediaType
import com.sweepclean.app.data.model.TreeNode
import com.sweepclean.app.data.repository.BinRepository
import com.sweepclean.app.data.repository.GalleryRepository
import com.sweepclean.app.data.repository.ReviewHistoryRepository
import com.sweepclean.app.data.repository.StorageScanner
import com.sweepclean.app.data.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class SwipeAction { KEEP, BIN }

data class SwipeRecord(
    val item: SwipeItem,
    val action: SwipeAction
)

data class MainUiState(
    val hasMediaPermission: Boolean = false,
    val hasAllFilesAccess: Boolean = false,
    val isScanning: Boolean = false,
    val isLoadingGallery: Boolean = false,
    val stats: StorageStats = StorageStats(),
    val allFiles: List<StorageFile> = emptyList(),
    val rootTree: TreeNode? = null,
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val emptyFolders: List<String> = emptyList(),
    // Category sorter state
    val selectedCategory: FileCategory = FileCategory.PDF,
    val sortOption: SortOption = SortOption.SIZE_DESC,
    val searchQuery: String = "",
    val selectedFileIds: Set<String> = emptySet(),
    // Multi-media Swiper state (Photos, Videos, Audio, PDFs)
    val allPhotos: List<GalleryPhoto> = emptyList(),
    val selectedSwipeType: SwipeMediaType = SwipeMediaType.PHOTO,
    val selectedSwipeFolder: String = "All",
    val swipeSortOption: SortOption = SortOption.DATE_DESC,
    val autoPlayEnabled: Boolean = true,
    val isVideoMuted: Boolean = false,
    val seenIdsByType: Map<SwipeMediaType, Set<String>> = emptyMap(),
    val swipeHistory: List<SwipeRecord> = emptyList(),
    val sessionBinnedBytes: Long = 0L,
    // Bin state
    val binItems: List<BinItem> = emptyList(),
    val isEmptyingBin: Boolean = false
) {
    val binnedPaths: Set<String>
        get() = binItems.mapTo(mutableSetOf()) { it.path }

    val binnedUris: Set<String>
        get() = binItems.mapNotNullTo(mutableSetOf()) { it.mediaStoreUri }

    val totalBinBytes: Long
        get() = binItems.sumOf { it.sizeBytes }

    val filteredFiles: List<StorageFile>
        get() {
            val query = searchQuery.trim().lowercase()
            val binned = binnedPaths
            val base = allFiles.filter { file ->
                if (file.path in binned) return@filter false
                val matchesCat = when (selectedCategory) {
                    FileCategory.ALL -> true
                    FileCategory.LARGE -> file.sizeBytes >= 50L * 1024L * 1024L
                    else -> file.category == selectedCategory
                }
                val matchesQuery = query.isEmpty() ||
                    file.name.lowercase().contains(query) ||
                    file.path.lowercase().contains(query)
                matchesCat && matchesQuery
            }
            return sortStorageFiles(base, sortOption)
        }

    private fun rawItemsForType(type: SwipeMediaType): List<SwipeItem> {
        return when (type) {
            SwipeMediaType.PHOTO -> allPhotos.map { p ->
                SwipeItem(
                    id = "photo_${p.id}",
                    type = SwipeMediaType.PHOTO,
                    name = p.name,
                    path = p.path,
                    mediaStoreUri = p.uriString,
                    folderName = p.bucketName.ifBlank { "Other" },
                    sizeBytes = p.sizeBytes,
                    dateMs = p.dateTakenMs,
                    width = p.width,
                    height = p.height
                )
            }
            SwipeMediaType.VIDEO -> allFiles
                .filter { it.category == FileCategory.VIDEO }
                .map { f ->
                    SwipeItem(
                        id = "video_${f.path}",
                        type = SwipeMediaType.VIDEO,
                        name = f.name,
                        path = f.path,
                        mediaStoreUri = f.mediaStoreUri,
                        folderName = File(f.path).parentFile?.name ?: "Videos",
                        sizeBytes = f.sizeBytes,
                        dateMs = f.lastModifiedMs
                    )
                }
            SwipeMediaType.AUDIO -> allFiles
                .filter { it.category == FileCategory.AUDIO }
                .map { f ->
                    SwipeItem(
                        id = "audio_${f.path}",
                        type = SwipeMediaType.AUDIO,
                        name = f.name,
                        path = f.path,
                        mediaStoreUri = f.mediaStoreUri,
                        folderName = File(f.path).parentFile?.name ?: "Audio",
                        sizeBytes = f.sizeBytes,
                        dateMs = f.lastModifiedMs
                    )
                }
            SwipeMediaType.PDF -> allFiles
                .filter { it.category == FileCategory.PDF }
                .map { f ->
                    SwipeItem(
                        id = "pdf_${f.path}",
                        type = SwipeMediaType.PDF,
                        name = f.name,
                        path = f.path,
                        mediaStoreUri = f.mediaStoreUri,
                        folderName = File(f.path).parentFile?.name ?: "PDFs",
                        sizeBytes = f.sizeBytes,
                        dateMs = f.lastModifiedMs
                    )
                }
        }
    }

    fun seenCountFor(type: SwipeMediaType): Int {
        return seenIdsByType[type]?.size ?: 0
    }

    val availableSwipeFolders: List<String>
        get() {
            val folders = rawItemsForType(selectedSwipeType)
                .map { it.folderName }
                .distinct()
                .sorted()
            return listOf("All") + folders
        }

    val swipeQueue: List<SwipeItem>
        get() {
            val seenIds = seenIdsByType[selectedSwipeType].orEmpty()
            val binnedP = binnedPaths
            val binnedU = binnedUris
            val filtered = rawItemsForType(selectedSwipeType).filter { item ->
                val matchesFolder = selectedSwipeFolder == "All" || item.folderName == selectedSwipeFolder
                val notSeen = item.id !in seenIds
                val notBinned = (item.path.isBlank() || item.path !in binnedP) &&
                    (item.mediaStoreUri == null || item.mediaStoreUri !in binnedU)
                matchesFolder && notSeen && notBinned
            }
            return when (swipeSortOption) {
                SortOption.SIZE_DESC -> filtered.sortedByDescending { it.sizeBytes }
                SortOption.SIZE_ASC -> filtered.sortedBy { it.sizeBytes }
                SortOption.DATE_DESC -> filtered.sortedByDescending { it.dateMs }
                SortOption.DATE_ASC -> filtered.sortedBy { it.dateMs }
                SortOption.NAME_ASC -> filtered.sortedBy { it.name.lowercase() }
            }
        }

    fun swipeRemainingCount(type: SwipeMediaType): Int {
        val seenIds = seenIdsByType[type].orEmpty()
        val binnedP = binnedPaths
        val binnedU = binnedUris
        return rawItemsForType(type).count { item ->
            item.id !in seenIds &&
                (item.path.isBlank() || item.path !in binnedP) &&
                (item.mediaStoreUri == null || item.mediaStoreUri !in binnedU)
        }
    }

    private fun sortStorageFiles(list: List<StorageFile>, option: SortOption): List<StorageFile> {
        return when (option) {
            SortOption.SIZE_DESC -> list.sortedByDescending { it.sizeBytes }
            SortOption.SIZE_ASC -> list.sortedBy { it.sizeBytes }
            SortOption.DATE_DESC -> list.sortedByDescending { it.lastModifiedMs }
            SortOption.DATE_ASC -> list.sortedBy { it.lastModifiedMs }
            SortOption.NAME_ASC -> list.sortedBy { it.name.lowercase() }
        }
    }
}

sealed class UiEvent {
    data class ShowMessage(val message: String) : UiEvent()
    data class RequestMediaDelete(val uris: List<Uri>) : UiEvent()
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val scanner = StorageScanner(application)
    private val galleryRepo = GalleryRepository(application)
    private val binRepo = BinRepository(application)
    private val reviewRepo = ReviewHistoryRepository(application)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private var pendingDeleteIds: Set<String> = emptySet()

    init {
        val savedBin = binRepo.loadBinItems()
        val savedSeen = reviewRepo.loadAllSeenIds()
        _uiState.update { it.copy(binItems = savedBin, seenIdsByType = savedSeen) }
        refreshPermissionsAndScan()
    }

    fun refreshPermissionsAndScan() {
        val ctx = getApplication<Application>()
        val hasMedia = FormatUtils.hasMediaPermissions(ctx)
        val hasAll = FormatUtils.hasAllFilesAccess()
        _uiState.update {
            it.copy(
                hasMediaPermission = hasMedia,
                hasAllFilesAccess = hasAll
            )
        }
        if (hasMedia || hasAll) {
            scanStorage()
            loadGallery()
        }
    }

    fun scanStorage() {
        if (_uiState.value.isScanning) return
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true) }
            val result = scanner.scanAll()
            _uiState.update {
                it.copy(
                    isScanning = false,
                    stats = result.stats,
                    allFiles = result.allFiles,
                    rootTree = result.rootTree,
                    duplicateGroups = result.duplicateGroups,
                    emptyFolders = result.emptyFolders
                )
            }
        }
    }

    fun loadGallery() {
        if (_uiState.value.isLoadingGallery) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingGallery = true) }
            val photos = galleryRepo.loadGalleryPhotos()
            _uiState.update {
                it.copy(
                    isLoadingGallery = false,
                    allPhotos = photos
                )
            }
        }
    }

    // --- Category sorter controls ---
    fun selectCategory(category: FileCategory) {
        _uiState.update { it.copy(selectedCategory = category, selectedFileIds = emptySet()) }
    }

    fun selectSortOption(option: SortOption) {
        _uiState.update { it.copy(sortOption = option) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun toggleFileSelection(fileId: String) {
        _uiState.update { state ->
            val updated = state.selectedFileIds.toMutableSet()
            if (!updated.add(fileId)) updated.remove(fileId)
            state.copy(selectedFileIds = updated)
        }
    }

    fun clearFileSelection() {
        _uiState.update { it.copy(selectedFileIds = emptySet()) }
    }

    fun selectAllFilteredFiles() {
        _uiState.update { state ->
            val allIds = state.filteredFiles.mapTo(mutableSetOf()) { it.id }
            val next = if (state.selectedFileIds.size == allIds.size && allIds.isNotEmpty()) {
                emptySet()
            } else {
                allIds
            }
            state.copy(selectedFileIds = next)
        }
    }

    fun binDuplicateKeepNewest(group: DuplicateGroup) {
        val extras = group.files.sortedByDescending { it.lastModifiedMs }.drop(1)
        if (extras.isEmpty()) return
        addFilesToBin(extras)
    }

    fun binAllDuplicatesKeepNewest() {
        val binned = _uiState.value.binnedPaths
        val extras = _uiState.value.duplicateGroups.flatMap { group ->
            group.files
                .filter { it.path !in binned }
                .sortedByDescending { it.lastModifiedMs }
                .drop(1)
        }
        if (extras.isEmpty()) {
            emitMessage("No duplicate extras left to bin")
            return
        }
        addFilesToBin(extras)
    }

    fun cleanEmptyFolders() {
        val folders = _uiState.value.emptyFolders
        if (folders.isEmpty()) {
            emitMessage("No empty folders found")
            return
        }
        viewModelScope.launch {
            val deleted = scanner.deleteEmptyFolders(folders)
            emitMessage("Removed $deleted empty folder(s)")
            scanStorage()
        }
    }

    fun moveSelectedFilesToBin() {
        val state = _uiState.value
        val toBin = state.filteredFiles.filter { it.id in state.selectedFileIds }
        if (toBin.isEmpty()) return
        addFilesToBin(toBin)
        _uiState.update { it.copy(selectedFileIds = emptySet()) }
    }

    fun moveFileToBin(file: StorageFile) {
        addFilesToBin(listOf(file))
    }

    fun moveNodeToBin(node: TreeNode) {
        if (node.isDirectory) return
        val file = StorageFile(
            id = node.path,
            name = node.name,
            path = node.path,
            sizeBytes = node.sizeBytes,
            lastModifiedMs = node.lastModifiedMs,
            category = FileCategory.fromFileName(node.name)
        )
        addFilesToBin(listOf(file))
    }

    private fun addFilesToBin(files: List<StorageFile>) {
        val current = _uiState.value.binItems
        val existingIds = current.mapTo(mutableSetOf()) { it.path }
        val newItems = files
            .filter { it.path !in existingIds }
            .map { f ->
                BinItem(
                    id = f.path,
                    name = f.name,
                    path = f.path,
                    sizeBytes = f.sizeBytes,
                    mediaStoreUri = f.mediaStoreUri,
                    isImage = f.category == FileCategory.IMAGE,
                    category = f.category
                )
            }
        if (newItems.isEmpty()) return
        val updated = newItems + current
        binRepo.saveBinItems(updated)
        _uiState.update { it.copy(binItems = updated) }
        val addedBytes = newItems.sumOf { it.sizeBytes }
        emitMessage("Moved ${newItems.size} item(s) to bin (${FormatUtils.formatBytes(addedBytes)})")
    }

    // --- Multi-Media Tinder Swipe controls ---
    fun selectSwipeType(type: SwipeMediaType) {
        _uiState.update { it.copy(selectedSwipeType = type, selectedSwipeFolder = "All") }
    }

    fun selectSwipeFolder(folder: String) {
        _uiState.update { it.copy(selectedSwipeFolder = folder) }
    }

    fun selectSwipeSortOption(option: SortOption) {
        _uiState.update { it.copy(swipeSortOption = option) }
    }

    fun toggleAutoPlay() {
        _uiState.update { it.copy(autoPlayEnabled = !it.autoPlayEnabled) }
    }

    fun toggleVideoMute() {
        _uiState.update { it.copy(isVideoMuted = !it.isVideoMuted) }
    }

    fun swipeRightKeep(item: SwipeItem) {
        reviewRepo.markSeen(item.type, item.id)
        _uiState.update { state ->
            val currentMap = state.seenIdsByType.toMutableMap()
            val updatedSet = currentMap[item.type].orEmpty() + item.id
            currentMap[item.type] = updatedSet
            state.copy(
                seenIdsByType = currentMap,
                swipeHistory = state.swipeHistory + SwipeRecord(item, SwipeAction.KEEP)
            )
        }
    }

    fun swipeLeftBin(item: SwipeItem) {
        val current = _uiState.value.binItems
        val alreadyBinned = current.any {
            (item.mediaStoreUri != null && it.mediaStoreUri == item.mediaStoreUri) ||
                (item.path.isNotBlank() && it.path == item.path)
        }
        reviewRepo.markSeen(item.type, item.id)

        val updatedBin = if (!alreadyBinned) {
            val binItem = BinItem(
                id = item.id,
                name = item.name,
                path = item.path,
                sizeBytes = item.sizeBytes,
                mediaStoreUri = item.mediaStoreUri,
                isImage = item.type == SwipeMediaType.PHOTO,
                category = item.category
            )
            listOf(binItem) + current
        } else {
            current
        }

        if (!alreadyBinned) {
            binRepo.saveBinItems(updatedBin)
        }

        _uiState.update { state ->
            val currentMap = state.seenIdsByType.toMutableMap()
            currentMap[item.type] = currentMap[item.type].orEmpty() + item.id
            state.copy(
                binItems = updatedBin,
                seenIdsByType = currentMap,
                swipeHistory = state.swipeHistory + SwipeRecord(item, SwipeAction.BIN),
                sessionBinnedBytes = state.sessionBinnedBytes + (if (!alreadyBinned) item.sizeBytes else 0L)
            )
        }
    }

    fun undoLastSwipe() {
        val state = _uiState.value
        val last = state.swipeHistory.lastOrNull() ?: return
        val updatedHistory = state.swipeHistory.dropLast(1)
        reviewRepo.unmarkSeen(last.item.type, last.item.id)

        val updatedSeenMap = state.seenIdsByType.toMutableMap()
        updatedSeenMap[last.item.type] = updatedSeenMap[last.item.type].orEmpty() - last.item.id

        if (last.action == SwipeAction.KEEP) {
            _uiState.update {
                it.copy(
                    seenIdsByType = updatedSeenMap,
                    swipeHistory = updatedHistory
                )
            }
        } else {
            val updatedBin = state.binItems.filterNot {
                it.id == last.item.id ||
                    (last.item.mediaStoreUri != null && it.mediaStoreUri == last.item.mediaStoreUri)
            }
            binRepo.saveBinItems(updatedBin)
            _uiState.update {
                it.copy(
                    binItems = updatedBin,
                    seenIdsByType = updatedSeenMap,
                    swipeHistory = updatedHistory,
                    sessionBinnedBytes = (it.sessionBinnedBytes - last.item.sizeBytes).coerceAtLeast(0L)
                )
            }
        }
        emitMessage("Undid last swipe")
    }

    fun resetSeenForCurrentType() {
        val type = _uiState.value.selectedSwipeType
        reviewRepo.clearSeen(type)
        _uiState.update { state ->
            val updatedMap = state.seenIdsByType.toMutableMap()
            updatedMap[type] = emptySet()
            state.copy(
                seenIdsByType = updatedMap,
                swipeHistory = state.swipeHistory.filterNot { it.item.type == type }
            )
        }
        emitMessage("Reset seen record for ${type.label}")
    }

    // --- Bin controls ---
    fun restoreBinItem(item: BinItem) {
        val updated = _uiState.value.binItems.filterNot { it.id == item.id }
        binRepo.saveBinItems(updated)
        // Also remove from seen record so restored items can be reviewed again
        val type = when (item.category) {
            FileCategory.IMAGE -> SwipeMediaType.PHOTO
            FileCategory.VIDEO -> SwipeMediaType.VIDEO
            FileCategory.AUDIO -> SwipeMediaType.AUDIO
            FileCategory.PDF -> SwipeMediaType.PDF
            else -> null
        }
        if (type != null) {
            reviewRepo.unmarkSeen(type, item.id)
        }
        _uiState.update { state ->
            val updatedSeenMap = state.seenIdsByType.toMutableMap()
            if (type != null) {
                updatedSeenMap[type] = updatedSeenMap[type].orEmpty() - item.id
            }
            state.copy(binItems = updated, seenIdsByType = updatedSeenMap)
        }
        emitMessage("Restored ${item.name}")
    }

    fun restoreAllBinItems() {
        val count = _uiState.value.binItems.size
        if (count == 0) return
        binRepo.saveBinItems(emptyList())
        _uiState.update { it.copy(binItems = emptyList()) }
        emitMessage("Restored $count item(s)")
    }

    fun emptyBin() {
        val items = _uiState.value.binItems
        if (items.isEmpty() || _uiState.value.isEmptyingBin) return

        viewModelScope.launch {
            _uiState.update { it.copy(isEmptyingBin = true) }
            val (deletedIds, consentUris) = withContext(Dispatchers.IO) {
                binRepo.deleteItemsDirectly(items)
            }

            val remainingAfterDirect = items.filterNot { it.id in deletedIds }
            val resolvedConsentUris = consentUris.toMutableList()
            if (consentUris.isEmpty() && remainingAfterDirect.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    remainingAfterDirect.forEach { item ->
                        val uri = item.mediaStoreUri?.let(Uri::parse)
                            ?: binRepo.getDeviceMediaStoreUriForPath(item.path)
                        if (uri != null) resolvedConsentUris += uri
                    }
                }
            }

            if (deletedIds.isNotEmpty()) {
                val freedBytes = items.filter { it.id in deletedIds }.sumOf { it.sizeBytes }
                binRepo.saveBinItems(remainingAfterDirect)
                _uiState.update { it.copy(binItems = remainingAfterDirect) }
                emitMessage("Deleted ${deletedIds.size} item(s) • Freed ${FormatUtils.formatBytes(freedBytes)}")
            }

            _uiState.update { it.copy(isEmptyingBin = false) }

            if (resolvedConsentUris.isNotEmpty()) {
                pendingDeleteIds = remainingAfterDirect.mapTo(mutableSetOf()) { it.id }
                _events.emit(UiEvent.RequestMediaDelete(resolvedConsentUris))
            } else {
                scanStorage()
                loadGallery()
            }
        }
    }

    fun onMediaDeleteResult(granted: Boolean) {
        if (granted) {
            val remaining = _uiState.value.binItems.filterNot { it.id in pendingDeleteIds }
            val freed = _uiState.value.binItems.filter { it.id in pendingDeleteIds }.sumOf { it.sizeBytes }
            val count = pendingDeleteIds.size
            binRepo.saveBinItems(remaining)
            _uiState.update { it.copy(binItems = remaining) }
            emitMessage("Deleted $count item(s) • Freed ${FormatUtils.formatBytes(freed)}")
            scanStorage()
            loadGallery()
        } else {
            emitMessage("Delete cancelled by user")
        }
        pendingDeleteIds = emptySet()
    }

    private fun emitMessage(msg: String) {
        viewModelScope.launch { _events.emit(UiEvent.ShowMessage(msg)) }
    }
}

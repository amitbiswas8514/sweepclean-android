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
import com.sweepclean.app.data.model.TreeNode
import com.sweepclean.app.data.repository.BinRepository
import com.sweepclean.app.data.repository.GalleryRepository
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

enum class SwipeAction { KEEP, BIN }

data class SwipeRecord(
    val photo: GalleryPhoto,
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
    // Gallery swiper state
    val allPhotos: List<GalleryPhoto> = emptyList(),
    val selectedBucket: String = "All Photos",
    val keptPhotoIds: Set<Long> = emptySet(),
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
            return when (sortOption) {
                SortOption.SIZE_DESC -> base.sortedByDescending { it.sizeBytes }
                SortOption.SIZE_ASC -> base.sortedBy { it.sizeBytes }
                SortOption.DATE_DESC -> base.sortedByDescending { it.lastModifiedMs }
                SortOption.DATE_ASC -> base.sortedBy { it.lastModifiedMs }
                SortOption.NAME_ASC -> base.sortedBy { it.name.lowercase() }
            }
        }

    val availableBuckets: List<String>
        get() {
            val buckets = allPhotos
                .map { it.bucketName }
                .distinct()
                .sorted()
            return listOf("All Photos") + buckets
        }

    val swipeQueue: List<GalleryPhoto>
        get() {
            val binned = binnedUris
            return allPhotos.filter { photo ->
                val matchesBucket = selectedBucket == "All Photos" || photo.bucketName == selectedBucket
                matchesBucket && photo.id !in keptPhotoIds && photo.uriString !in binned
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

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private var pendingDeleteIds: Set<String> = emptySet()

    init {
        val savedBin = binRepo.loadBinItems()
        _uiState.update { it.copy(binItems = savedBin) }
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

    // --- Gallery Tinder Swipe controls ---
    fun selectBucket(bucket: String) {
        _uiState.update { it.copy(selectedBucket = bucket) }
    }

    fun swipeRightKeep(photo: GalleryPhoto) {
        _uiState.update { state ->
            state.copy(
                keptPhotoIds = state.keptPhotoIds + photo.id,
                swipeHistory = state.swipeHistory + SwipeRecord(photo, SwipeAction.KEEP)
            )
        }
    }

    fun swipeLeftBin(photo: GalleryPhoto) {
        val current = _uiState.value.binItems
        if (current.any { it.mediaStoreUri == photo.uriString || (photo.path.isNotBlank() && it.path == photo.path) }) {
            return
        }
        val binItem = BinItem(
            id = "img_${photo.id}",
            name = photo.name,
            path = photo.path,
            sizeBytes = photo.sizeBytes,
            mediaStoreUri = photo.uriString,
            isImage = true,
            category = FileCategory.IMAGE
        )
        val updated = listOf(binItem) + current
        binRepo.saveBinItems(updated)
        _uiState.update { state ->
            state.copy(
                binItems = updated,
                swipeHistory = state.swipeHistory + SwipeRecord(photo, SwipeAction.BIN),
                sessionBinnedBytes = state.sessionBinnedBytes + photo.sizeBytes
            )
        }
    }

    fun undoLastSwipe() {
        val state = _uiState.value
        val last = state.swipeHistory.lastOrNull() ?: return
        val updatedHistory = state.swipeHistory.dropLast(1)

        if (last.action == SwipeAction.KEEP) {
            _uiState.update {
                it.copy(
                    keptPhotoIds = it.keptPhotoIds - last.photo.id,
                    swipeHistory = updatedHistory
                )
            }
        } else {
            val updatedBin = state.binItems.filterNot {
                it.id == "img_${last.photo.id}" || it.mediaStoreUri == last.photo.uriString
            }
            binRepo.saveBinItems(updatedBin)
            _uiState.update {
                it.copy(
                    binItems = updatedBin,
                    swipeHistory = updatedHistory,
                    sessionBinnedBytes = (it.sessionBinnedBytes - last.photo.sizeBytes).coerceAtLeast(0L)
                )
            }
        }
        emitMessage("Undid last swipe")
    }

    fun resetKeptSession() {
        _uiState.update { it.copy(keptPhotoIds = emptySet(), swipeHistory = emptyList(), sessionBinnedBytes = 0L) }
    }

    // --- Bin controls ---
    fun restoreBinItem(item: BinItem) {
        val updated = _uiState.value.binItems.filterNot { it.id == item.id }
        binRepo.saveBinItems(updated)
        _uiState.update { it.copy(binItems = updated) }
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

            // Enrich any items that still couldn't be deleted directly with MediaStore URIs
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

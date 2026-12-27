package com.sweepclean.app.data.repository

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.sweepclean.app.data.model.BinItem
import com.sweepclean.app.data.model.FileCategory
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Persists queued trash-bin items locally so the user never loses swipe decisions
 * across app restarts before emptying the bin.
 */
class BinRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadBinItems(): List<BinItem> {
        val raw = prefs.getString(KEY_ITEMS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val categoryName = obj.optString("category", FileCategory.OTHER.name)
                    val category = runCatching { FileCategory.valueOf(categoryName) }
                        .getOrDefault(FileCategory.OTHER)
                    add(
                        BinItem(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            path = obj.getString("path"),
                            sizeBytes = obj.getLong("sizeBytes"),
                            mediaStoreUri = obj.optString("mediaStoreUri").ifBlank { null },
                            isImage = obj.optBoolean("isImage", false),
                            category = category,
                            addedAtMs = obj.optLong("addedAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveBinItems(items: List<BinItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("path", item.path)
                put("sizeBytes", item.sizeBytes)
                put("mediaStoreUri", item.mediaStoreUri ?: "")
                put("isImage", item.isImage)
                put("category", item.category.name)
                put("addedAtMs", item.addedAtMs)
            }
            arr.put(obj)
        }
        prefs.edit().putString(KEY_ITEMS, arr.toString()).apply()
    }

    /**
     * Permanently deletes a list of bin items where direct deletion is permitted.
     * Returns pair of (deletedIds, failedMediaStoreUrisNeedingSystemDialog).
     */
    fun deleteItemsDirectly(items: List<BinItem>): Pair<Set<String>, List<Uri>> {
        val deletedIds = mutableSetOf<String>()
        val needsConsentUris = mutableListOf<Uri>()

        for (item in items) {
            var deleted = false
            // Try direct file delete first (succeeds when MANAGE_EXTERNAL_STORAGE is granted)
            val file = File(item.path)
            if (file.exists()) {
                deleted = runCatching { file.delete() }.getOrDefault(false)
            }

            if (deleted) {
                // Keep MediaStore in sync if we have a URI
                item.mediaStoreUri?.let { uriStr ->
                    runCatching { context.contentResolver.delete(Uri.parse(uriStr), null, null) }
                }
                deletedIds += item.id
                continue
            }

            // If file doesn't exist at all, clean it from our bin list
            if (!file.exists() && item.mediaStoreUri == null) {
                deletedIds += item.id
                continue
            }

            // Otherwise try MediaStore delete or queue for Android 11+ delete consent dialog
            if (item.mediaStoreUri != null) {
                val uri = Uri.parse(item.mediaStoreUri)
                val rows = runCatching {
                    context.contentResolver.delete(uri, null, null)
                }.getOrDefault(0)
                if (rows > 0) {
                    deletedIds += item.id
                } else {
                    needsConsentUris += uri
                }
            }
        }

        // Remove stale entries if MediaStore files are gone
        return deletedIds to needsConsentUris
    }

    fun getDeviceMediaStoreUriForPath(path: String): Uri? {
        return try {
            val projection = arrayOf(MediaStore.MediaColumns._ID)
            val selection = "${MediaStore.MediaColumns.DATA} = ?"
            context.contentResolver.query(
                MediaStore.Files.getContentUri("external"),
                projection,
                selection,
                arrayOf(path),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(0)
                    Uri.withAppendedPath(MediaStore.Files.getContentUri("external"), id.toString())
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val PREFS_NAME = "sweepclean_bin_prefs"
        private const val KEY_ITEMS = "bin_items_json"
    }
}

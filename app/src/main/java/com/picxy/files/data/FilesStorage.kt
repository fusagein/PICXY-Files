package com.picxy.files.data

import android.content.Context
import org.json.JSONArray

enum class FileSortOption(val label: String) {
    NAME("Name"),
    DATE("Date"),
    SIZE("Size"),
    TYPE("Type")
}

data class FilesSettings(
    val showHidden: Boolean = false,
    val foldersFirst: Boolean = true,
    val sortOption: FileSortOption = FileSortOption.NAME,
    val ascending: Boolean = true,
    val confirmDelete: Boolean = true,
    val hapticsEnabled: Boolean = true
)

class FilesStorage(context: Context) {
    private val prefs = context.getSharedPreferences("picxy_files_prefs", Context.MODE_PRIVATE)

    fun loadSettings(): FilesSettings {
        return FilesSettings(
            showHidden = prefs.getBoolean("show_hidden", false),
            foldersFirst = prefs.getBoolean("folders_first", true),
            sortOption = runCatching {
                FileSortOption.valueOf(prefs.getString("sort_opt", FileSortOption.NAME.name)!!)
            }.getOrDefault(FileSortOption.NAME),
            ascending = prefs.getBoolean("sort_asc", true),
            confirmDelete = prefs.getBoolean("confirm_delete", true),
            hapticsEnabled = prefs.getBoolean("haptics", true)
        )
    }

    fun saveSettings(s: FilesSettings) {
        prefs.edit()
            .putBoolean("show_hidden", s.showHidden)
            .putBoolean("folders_first", s.foldersFirst)
            .putString("sort_opt", s.sortOption.name)
            .putBoolean("sort_asc", s.ascending)
            .putBoolean("confirm_delete", s.confirmDelete)
            .putBoolean("haptics", s.hapticsEnabled)
            .apply()
    }

    fun loadFavorites(): Set<String> {
        val raw = prefs.getString("favorites_json", null) ?: return emptySet()
        return try {
            val arr = JSONArray(raw)
            buildSet { for (i in 0 until arr.length()) add(arr.getString(i)) }
        } catch (_: Exception) {
            emptySet()
        }
    }

    fun saveFavorites(paths: Set<String>) {
        val arr = JSONArray(paths.sorted())
        prefs.edit().putString("favorites_json", arr.toString()).apply()
    }
}

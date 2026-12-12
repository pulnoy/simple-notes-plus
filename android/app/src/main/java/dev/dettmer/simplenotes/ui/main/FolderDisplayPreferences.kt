package dev.dettmer.simplenotes.ui.main

import android.content.SharedPreferences
import androidx.core.content.edit
import dev.dettmer.simplenotes.utils.Constants

/** Local display choices, independent from note and folder synchronization. */
internal class FolderDisplayPreferences(private val prefs: SharedPreferences) {
    private fun key(folder: String?, favorites: Boolean): String = when {
        favorites -> "folder_view_favorites"
        folder == null -> "folder_view_all"
        else -> "folder_view_named_$folder"
    }

    fun get(folder: String?, favorites: Boolean = false): String {
        val fallback = prefs.getString(Constants.KEY_DISPLAY_MODE, Constants.DEFAULT_DISPLAY_MODE)
        return if (prefs.getString(key(folder, favorites), fallback) == "list") "list" else "grid"
    }

    fun set(folder: String?, favorites: Boolean, mode: String) {
        require(mode == "list" || mode == "grid")
        prefs.edit { putString(key(folder, favorites), mode) }
    }

    fun rename(oldName: String, newName: String) {
        val oldKey = key(oldName, false)
        if (prefs.contains(oldKey)) {
            prefs.edit {
                putString(key(newName, false), prefs.getString(oldKey, "grid"))
                remove(oldKey)
            }
        }
    }
}

package dev.dettmer.simplenotes.ui.main.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.dettmer.simplenotes.R
import dev.dettmer.simplenotes.models.Folder

@Composable
fun SearchFolderScope(
    folders: List<Folder>,
    current: String?,
    favorites: Boolean,
    actions: HomeFolderActions,
    onSort: () -> Unit,
    onFilters: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val name = if (favorites) stringResource(R.string.home_favorites) else current ?: stringResource(R.string.home_all_notes)
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Box(Modifier.weight(1f)) {
            TextButton(onClick = { expanded = true }) { Text(stringResource(R.string.home_search_scope, name) + " ▾") }
            DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.home_favorites)) },
                    onClick = {
                        expanded = false
                        actions.favorites()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.home_all_notes)) },
                    onClick = {
                        expanded = false
                        actions.select(null)
                    }
                )
                folders.forEach { folder ->
                    DropdownMenuItem(
                        text = { Text(folder.name) },
                        onClick = {
                            expanded = false
                            actions.select(folder.name)
                        }
                    )
                }
            }
        }
        TextButton(onClick = onSort) { Text(stringResource(R.string.sort_notes) + " ▾") }
        IconButton(onClick = onFilters) { Icon(Icons.Outlined.Tune, stringResource(R.string.toggle_filter_row)) }
    }
}

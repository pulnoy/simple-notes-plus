package dev.dettmer.simplenotes.ui.main.components

import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.dettmer.simplenotes.R
import dev.dettmer.simplenotes.models.Folder
import dev.dettmer.simplenotes.models.childrenOf
import dev.dettmer.simplenotes.ui.theme.NoteColorPalette

private const val MAX_DRAWER_DEPTH = 4
private const val DRAWER_INDENT_DP = 12

@Composable
fun FolderDestinations(
    folders: List<Folder>,
    currentFolder: String?,
    actions: HomeFolderActions,
    modifier: Modifier = Modifier,
    highlightAll: Boolean = false,
    reorderEnabled: Boolean = false
) {
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val drag = remember(list) { FolderDragState(list, scope) }
    val expanded = remember { mutableStateMapOf<String, Boolean>() }
    DisposableEffect(reorderEnabled) {
        drag.cancel()
        onDispose { drag.cancel() }
    }
    LazyColumn(
        modifier.padding(horizontal = 16.dp).onGloballyPositioned { drag.listCoordinates = it },
        state = list,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            FolderDestination(
                stringResource(R.string.home_favorites),
                actions.isFavorites,
                actions.favorites,
                actions = actions,
                virtual = true,
                favorites = true
            )
        }
        item {
            FolderDestination(
                stringResource(R.string.home_all_notes),
                highlightAll && currentFolder == null && !actions.isFavorites,
                { actions.select(null) },
                actions = actions,
                virtual = true
            )
        }
        items(
            if (highlightAll) visibleFolderTree(folders, expanded.keys) else folders.map { it to 0 },
            key = { it.first.name }
        ) { (folder, depth) ->
            val siblings = folders.childrenOf(folder.parentName)
            val index = siblings.indexOfFirst { it.name == folder.name }
            val hasChildren = highlightAll && folders.childrenOf(folder.name).isNotEmpty()
            FolderDestination(
                folder.name, currentFolder == folder.name || drag.target == folder.name,
                { actions.select(folder.name) }, actions, folder, depth,
                (index > 0 && (!highlightAll || reorderEnabled)) to (index < siblings.lastIndex && (!highlightAll || reorderEnabled)),
                Modifier.animateItem().zIndex(if (drag.source == folder.name) 1f else 0f)
                    .graphicsLayer { translationY = drag.translation(folder.name) },
                longPressMenu = !reorderEnabled,
                hasChildren = hasChildren,
                expanded = expanded[folder.name] == true,
                onToggleExpanded = {
                    if (expanded[folder.name] == true) expanded.remove(folder.name)
                    else expanded[folder.name] = true
                },
                dragHandle = { if (reorderEnabled) FolderDragHandle(folder.name, drag, folders, actions.move) }
            )
        }
        item {
            Surface(
                onClick = actions.add,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.Add, null)
                    Text(stringResource(R.string.fab_create_folder))
                }
            }
        }
    }
}

@Composable
@Suppress("LongParameterList") // Folder row appearance, virtual destination and interaction callbacks.
private fun FolderDestination(
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    actions: HomeFolderActions? = null,
    folder: Folder? = null,
    depth: Int = 0,
    movement: Pair<Boolean, Boolean> = false to false,
    modifier: Modifier = Modifier,
    virtual: Boolean = false,
    favorites: Boolean = false,
    longPressMenu: Boolean = true,
    hasChildren: Boolean = false,
    expanded: Boolean = false,
    onToggleExpanded: () -> Unit = {},
    dragHandle: @Composable () -> Unit = {}
) {
    var menu by remember(name, longPressMenu, folder?.order) { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val background = NoteColorPalette.resolveContainer(folder?.color, dark).takeOrElse {
        if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
    }
    Surface(
        modifier = modifier.fillMaxWidth().combinedClickable(
            onClick = onClick,
            onLongClick = if (longPressMenu) ({ menu = true }) else null
        )
            .padding(start = (depth.coerceAtMost(MAX_DRAWER_DEPTH) * DRAWER_INDENT_DP).dp)
            .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .testTag("home_folder_$name"),
        shape = RoundedCornerShape(16.dp),
        color = background
    ) {
        Row(
            Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (depth > 0) {
                val lineColor = MaterialTheme.colorScheme.outlineVariant
                Canvas(Modifier.padding(end = 4.dp).size(8.dp, 32.dp)) {
                    drawLine(lineColor, androidx.compose.ui.geometry.Offset(size.width / 2, 0f),
                        androidx.compose.ui.geometry.Offset(size.width / 2, size.height), 1.dp.toPx())
                }
            }
            if (hasChildren) {
                IconButton(onClick = onToggleExpanded, modifier = Modifier.size(32.dp).testTag("home_folder_expand_$name")) {
                    Icon(
                        if (expanded) Icons.Default.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = stringResource(
                            if (expanded) R.string.action_collapse_section else R.string.action_expand_section,
                            name
                        )
                    )
                }
            }
            Icon(
                if (favorites) Icons.Default.Star else folderIcon(folder?.icon),
                null,
                tint = if (favorites) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Text(
                name,
                modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            dragHandle()
            if (actions != null) {
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Default.MoreVert, stringResource(R.string.home_folder_menu, name))
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        FolderDestinationMenu(name, actions, virtual, favorites, movement) { menu = false }
                    }
                }
            }
        }
    }
}

/** Drawer branches start closed; children only enter the list after their parent is expanded. */
internal fun visibleFolderTree(folders: List<Folder>, expanded: Set<String>): List<Pair<Folder, Int>> {
    val visible = mutableListOf<Pair<Folder, Int>>()
    val visited = mutableSetOf<String>()
    fun visit(folder: Folder, depth: Int) {
        if (!visited.add(folder.name)) return
        visible += folder to depth
        if (folder.name in expanded) folders.childrenOf(folder.name).forEach { visit(it, depth + 1) }
    }
    folders.childrenOf(null).forEach { visit(it, 0) }
    folders.filter { it.name !in visited && it.parentName != null && folders.none { parent -> parent.name == it.parentName } }
        .forEach { visit(it, 0) }
    return visible
}

@Composable
private fun FolderDestinationMenu(
    name: String,
    actions: HomeFolderActions,
    virtual: Boolean,
    favorites: Boolean,
    movement: Pair<Boolean, Boolean>,
    onDismiss: () -> Unit
) {
    val viewKey = if (virtual) null else name
    val mode = actions.viewFor(viewKey, favorites)
    DropdownMenuItem(
        text = { Text(stringResource(R.string.home_view_grid) + if (mode == "grid") " ✓" else "") },
        onClick = {
            onDismiss()
            actions.setView(viewKey, favorites, "grid")
        }
    )
    DropdownMenuItem(
        text = { Text(stringResource(R.string.home_view_list) + if (mode == "list") " ✓" else "") },
        onClick = {
            onDismiss()
            actions.setView(viewKey, favorites, "list")
        }
    )
    if (!virtual) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.folder_create_child)) },
            onClick = {
                onDismiss()
                actions.addChild(name)
            }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.folder_customize)) },
            onClick = {
                onDismiss()
                actions.customize(name)
            }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.folder_move_up)) },
            enabled = movement.first,
            onClick = {
                onDismiss()
                actions.move(name, -1)
            }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.folder_move_down)) },
            enabled = movement.second,
            onClick = {
                onDismiss()
                actions.move(name, 1)
            }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.home_rename)) },
            onClick = {
                onDismiss()
                actions.rename(name)
            }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.home_delete_folder)) },
            onClick = {
                onDismiss()
                actions.delete(name)
            }
        )
    }
}

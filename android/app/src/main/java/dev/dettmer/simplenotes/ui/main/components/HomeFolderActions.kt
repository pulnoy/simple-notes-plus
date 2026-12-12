package dev.dettmer.simplenotes.ui.main.components

data class HomeFolderActions(
    val select: (String?) -> Unit,
    val add: () -> Unit,
    val rename: (String) -> Unit,
    val delete: (String) -> Unit,
    val customize: (String) -> Unit = {},
    val move: (String, Int) -> Unit = { _, _ -> },
    val addChild: (String) -> Unit = {},
    val favorites: () -> Unit = {},
    val isFavorites: Boolean = false,
    val setView: (String?, Boolean, String) -> Unit = { _, _, _ -> },
    val viewFor: (String?, Boolean) -> String = { _, _ -> "grid" }
)

package dev.dettmer.simplenotes.ui.editor

import android.net.Uri
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.insert
import androidx.compose.ui.text.TextRange
import dev.dettmer.simplenotes.markdown.ImageAlign
import dev.dettmer.simplenotes.markdown.buildImageAlt

/**
 * 🆕 v2.12.0: Hängt [uris] sequenziell als Assets an (Kompression + Store via
 * attachImage) und fügt je ein `![](.assets/…)` auf eigener Zeile ein.
 * Gemeinsamer Pfad für Multi-Picker und Clipboard-Bild-Paste.
 */
internal suspend fun attachAndInsertImages(
    viewModel: NoteEditorViewModel,
    textFieldState: TextFieldState,
    uris: List<Uri>
) {
    uris.forEach { uri ->
        viewModel.attachImage(uri)?.let { assetName ->
            insertImageMarkdownOnOwnLine(textFieldState, assetName, viewModel.defaultImageSizePercent)
        }
    }
}

/**
 * Fügt `![|sizePercent](.assets/…)` mit führendem Umbruch ein, wenn der Cursor nicht am
 * Zeilenanfang steht — bei mehreren Bildern landet so jeder Link auf einer eigenen Zeile
 * (Renderer erwartet Bild-Links als eigene Zeile).
 */
internal fun insertImageMarkdownOnOwnLine(state: TextFieldState, assetName: String, sizePercent: Int) {
    state.edit {
        val start = selection.min
        val atLineStart = start == 0 || asCharSequence()[start - 1] == '\n'
        val alt = buildImageAlt("", sizePercent, ImageAlign.CENTER)
        val link = (if (atLineStart) "" else "\n") + "![$alt](.assets/$assetName)"
        insert(start, link)
        selection = TextRange(start + link.length)
    }
}

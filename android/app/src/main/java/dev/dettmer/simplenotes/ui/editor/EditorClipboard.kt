package dev.dettmer.simplenotes.ui.editor

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.content.TransferableContent
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.delete
import androidx.compose.foundation.text.input.insert
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.text.TextRange
import dev.dettmer.simplenotes.markdown.HtmlToMarkdown
import dev.dettmer.simplenotes.utils.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 🆕 v2.12.0: Paste-Handler für das Content-Feld. Bilder zuerst („Bild kopieren"
 * in Chrome legt Uri **und** ein <img>-HTML-Fragment in die ClipData — das Bild ist
 * das, was der Nutzer will), dann HTML→Markdown. Rückgabe `null` = konsumiert,
 * sonst geht [transferable] den normalen Paste-Weg.
 *
 * HTML-Konvertierung läuft zweistufig: Rohtext synchron (eigener Undo-Eintrag),
 * Markdown-Ersetzung async off-main (zweiter Undo-Eintrag → direktes Undo stellt
 * den Rohtext wieder her).
 */
@OptIn(ExperimentalFoundationApi::class)
internal fun handlePastedContent(
    transferable: TransferableContent,
    context: Context,
    textFieldState: TextFieldState,
    scope: CoroutineScope,
    onPasteImages: (List<Uri>) -> Unit,
    convertPastedHtml: suspend (String, String) -> String
): TransferableContent? {
    val clipData = transferable.clipEntry.clipData
    val html = transferable.clipEntry.firstHtmlText()
    val imageUris = (0 until clipData.itemCount)
        .mapNotNull { clipData.getItemAt(it).uri }
        .filter { context.contentResolver.getType(it)?.startsWith("image/") == true }
    if (imageUris.isNotEmpty() && (html == null || !HtmlToMarkdown.containsVisibleText(html))) {
        onPasteImages(imageUris)
        return null
    }

    if (html == null || !HtmlToMarkdown.hasRichContent(html)) {
        return transferable // nicht zuständig → normaler Paste
    }
    // ponytail: gegen die style-gestrippte Länge messen — Chrome inlined computed
    // styles, die den Clip weit über den Cap blähen; convert() bekommt trotzdem das
    // Original-HTML (off-main, Größe egal dort), damit style-Attribut-Fett/Kursiv bleibt.
    val measured = HtmlToMarkdown.stripStyleAttributes(html).length
    if (measured > HtmlToMarkdown.MAX_HTML_LENGTH) {
        Logger.d("HtmlPaste", "over cap: raw=${html.length} stripped=$measured → plaintext fallback")
        return transferable // nicht zuständig → normaler Paste
    }

    val plain = clipData.getItemAt(0).coerceToText(context).toString()
    val sel = textFieldState.selection
    val start = sel.min
    // Stufe 1 (synchron): Rohtext einfügen
    textFieldState.edit {
        if (!sel.collapsed) delete(sel.min, sel.max)
        insert(start, plain)
        selection = TextRange(start + plain.length)
    }
    // Stufe 2 (async, off-main): zu Markdown ersetzen
    scope.launch {
        val markdown = convertPastedHtml(html, plain)
        if (markdown == plain) Logger.d("HtmlPaste", "convert() returned fallback: raw=${html.length}")
        val end = start + plain.length
        // Guard: nur ersetzen, wenn der Rohtext dort noch unverändert steht
        // (Nutzer könnte während der Konvertierung getippt haben)
        if (markdown != plain &&
            textFieldState.text.length >= end &&
            textFieldState.text.subSequence(start, end).toString() == plain
        ) {
            textFieldState.edit {
                replace(start, end, markdown)
                selection = TextRange(start + markdown.length)
            }
        }
    }
    return null // konsumiert
}

/** First non-blank `text/html` payload across all clip items, or null. */
private fun ClipEntry.firstHtmlText(): String? {
    val data = clipData
    for (i in 0 until data.itemCount) {
        val html = data.getItemAt(i).htmlText
        if (!html.isNullOrBlank()) return html
    }
    return null
}

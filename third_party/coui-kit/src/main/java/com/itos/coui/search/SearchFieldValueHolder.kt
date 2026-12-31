package com.itos.coui.search

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/**
 * Keeps the search field's own [TextFieldValue] authoritative so IME composition and selection
 * survive recomposition. The host only stores the query string, which can trail the live field by
 * a frame; rebuilding the field from that stale string would commit the composition early and put
 * the composing letters at position 0.
 */
@Stable
internal class SearchFieldValueHolder(initialText: String) {
    var field by mutableStateOf(TextFieldValue(initialText, TextRange(initialText.length)))
        private set
    private var syncedText = initialText
    private var hostValue = initialText

    fun onEdit(next: TextFieldValue): Boolean {
        field = next
        if (next.text == syncedText) return false
        syncedText = next.text
        return true
    }

    fun syncHostValue(value: String) {
        if (value == hostValue) {
            if (value == field.text) syncedText = value
            return
        }
        hostValue = value
        if (value == field.text) {
            syncedText = value
            return
        }
        field = TextFieldValue(value, TextRange(value.length))
        syncedText = value
    }
}

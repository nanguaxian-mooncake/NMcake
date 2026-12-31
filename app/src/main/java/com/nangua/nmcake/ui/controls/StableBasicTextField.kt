package com.nangua.nmcake.ui.controls

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation

/**
 * String-based [BasicTextField] wrapper that keeps IME composition and selection intact.
 *
 * The framework String overload rebuilds its internal [TextFieldValue] whenever its remembered
 * state is recreated (selection falls back to 0, so composing pinyin lands in front of existing
 * text) and forces `copy(text = value)` back while the host is still one frame behind. This
 * wrapper keeps the field's own [TextFieldValue] authoritative, starts with the cursor at the
 * end, and only accepts an external text change when the host value itself changed and differs
 * from what the field last emitted.
 */
@Composable
internal fun StableBasicTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = TextStyle.Default,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    onTextLayout: (TextLayoutResult) -> Unit = {},
    interactionSource: MutableInteractionSource? = null,
    cursorBrush: Brush = SolidColor(Color.Black),
    moveCursorToEndOnFocus: Boolean = false,
    decorationBox: @Composable (innerTextField: @Composable () -> Unit) -> Unit = { it() },
) {
    val holder = remember { StableTextFieldHolder(value) }
    SideEffect { holder.syncHostValue(value) }
    val fieldModifier = if (moveCursorToEndOnFocus) {
        modifier.onFocusChanged { if (it.isFocused) holder.moveCursorToEnd() }
    } else modifier
    BasicTextField(
        value = holder.field,
        onValueChange = { next ->
            if (holder.onEdit(next)) onValueChange(next.text)
        },
        modifier = fieldModifier,
        enabled = enabled,
        readOnly = readOnly,
        textStyle = textStyle,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        visualTransformation = visualTransformation,
        onTextLayout = onTextLayout,
        interactionSource = interactionSource,
        cursorBrush = cursorBrush,
        decorationBox = decorationBox,
    )
}

@Stable
internal class StableTextFieldHolder(initialText: String) {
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
            // A recomposition that still carries the value we already processed: either the host
            // has not echoed our edit yet or nothing changed. Never rebuild the field from it, or
            // an active IME composition would be committed early.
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

    fun moveCursorToEnd() {
        val end = TextRange(field.text.length)
        if (field.selection != end || field.composition != null) {
            field = field.copy(selection = end, composition = null)
        }
    }
}

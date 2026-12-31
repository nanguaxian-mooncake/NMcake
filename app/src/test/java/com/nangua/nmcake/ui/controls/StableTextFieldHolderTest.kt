package com.nangua.nmcake.ui.controls

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StableTextFieldHolderTest {
    @Test
    fun initialCursorSitsAtTheEndOfExistingText() {
        val holder = StableTextFieldHolder("广东理工")
        assertEquals("广东理工", holder.field.text)
        assertEquals(TextRange(4), holder.field.selection)
    }

    @Test
    fun composingEditKeepsSelectionAndComposition() {
        val holder = StableTextFieldHolder("广东理工")
        val composing = TextFieldValue("广东理工zy", selection = TextRange(6), composition = TextRange(4, 6))
        assertTrue(holder.onEdit(composing))
        assertEquals(composing, holder.field)
        assertTrue(holder.field.composition == TextRange(4, 6))
    }

    @Test
    fun staleHostValueDoesNotClobberLiveComposition() {
        val holder = StableTextFieldHolder("广东理工")
        holder.syncHostValue("广东理工")
        val composing = TextFieldValue("广东理工z", selection = TextRange(5), composition = TextRange(4, 5))
        holder.onEdit(composing)
        // Host recomposes with the previous value before it echoes the composing text.
        holder.syncHostValue("广东理工")
        assertEquals(composing, holder.field)
        // Echo of the composed text keeps the composition intact.
        holder.syncHostValue("广东理工z")
        assertEquals(composing, holder.field)
        assertTrue(holder.field.composition == TextRange(4, 5))
    }

    @Test
    fun externalChangeReplacesTextAndPlacesCursorAtEnd() {
        val holder = StableTextFieldHolder("广东理工")
        holder.syncHostValue("广东理工")
        holder.onEdit(TextFieldValue("广东理工z", selection = TextRange(5), composition = TextRange(4, 5)))
        holder.syncHostValue("广东理工z")
        // The clear button commits an empty query from the host side.
        holder.syncHostValue("")
        assertEquals("", holder.field.text)
        assertEquals(TextRange(0), holder.field.selection)
        assertNull(holder.field.composition)
        // A fresh programmatic draft is accepted with the cursor at the end.
        holder.syncHostValue("五邑大学")
        assertEquals("五邑大学", holder.field.text)
        assertEquals(TextRange(4), holder.field.selection)
    }

    @Test
    fun editReturnsFalseOnlyWhenTextIsUnchanged() {
        val holder = StableTextFieldHolder("abc")
        // Selection-only change must not notify the host.
        assertFalse(holder.onEdit(TextFieldValue("abc", selection = TextRange(0))))
        assertEquals(TextRange(0), holder.field.selection)
        assertTrue(holder.onEdit(TextFieldValue("abcd", selection = TextRange(4))))
    }

    @Test
    fun moveCursorToEndClearsComposition() {
        val holder = StableTextFieldHolder("广东")
        holder.onEdit(TextFieldValue("广东l", selection = TextRange(2), composition = TextRange(2, 3)))
        holder.moveCursorToEnd()
        assertEquals(TextRange(3), holder.field.selection)
        assertNull(holder.field.composition)
    }
}

package com.nangua.nmcake.feature.importing

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.nangua.nmcake.core.ui.controls.AlphabetFastScroller

@Composable
internal fun EduSchoolFastScroller(
    listState: LazyListState,
    sectionPositions: Map<String, Int>,
    dark: Boolean,
    topPadding: Dp,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    AlphabetFastScroller(
        listState = listState,
        sectionPositions = sectionPositions,
        dark = dark,
        topPadding = topPadding,
        bottomPadding = bottomPadding,
        modifier = modifier,
    )
}

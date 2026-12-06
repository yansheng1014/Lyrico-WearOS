package com.yansheng.lyrico.wear.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import kotlinx.coroutines.launch

/**
 * Enables hardware crown / bezel rotary scrolling for ScalingLazyColumn on Wear OS.
 */
fun Modifier.wearRotaryScroll(listState: ScalingLazyListState): Modifier = composed {
    val focusRequester = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }
    this
        .onRotaryScrollEvent { event ->
            scope.launch {
                listState.scrollBy(event.verticalScrollPixels)
            }
            true
        }
        .focusRequester(focusRequester)
        .focusable()
}

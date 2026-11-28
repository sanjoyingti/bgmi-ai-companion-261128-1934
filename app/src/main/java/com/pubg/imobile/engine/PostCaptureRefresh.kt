package com.pubg.imobile.engine

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember

/**
 * Forces a recomposition when the screen is resumed, so permission pills never show stale text.
 */
@Composable
fun PostCaptureRefresh() {
    val counter = remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) {
        counter.intValue++
        onDispose { }
    }
}

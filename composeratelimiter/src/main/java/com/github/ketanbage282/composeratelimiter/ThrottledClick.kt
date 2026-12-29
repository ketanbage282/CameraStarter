package com.github.ketanbage282.composeratelimiter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/** Runs onClick at most once per interval; extra taps are dropped. */
@Composable
fun rememberThrottledClick(intervalMs: Long = 500, onClick: () -> Unit): () -> Unit {
    val latest by rememberUpdatedState(onClick)
    return remember(intervalMs) {
        val throttle = Throttle(intervalMs)
        val click: () -> Unit = { if (throttle.tryAcquire()) latest() }
        click
    }
}
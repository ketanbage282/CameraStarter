package com.github.ketanbage282.composeratelimiter

internal class Throttle(
    private val intervalMs: Long,
    private val clockMs: () -> Long = { System.nanoTime() / 1_000_000 }
) {
    private var lastMs: Long? = null

    fun tryAcquire(): Boolean {
        val now = clockMs()
        val last = lastMs
        if (last != null && now - last < intervalMs) return false
        lastMs = now
        return true
    }
}
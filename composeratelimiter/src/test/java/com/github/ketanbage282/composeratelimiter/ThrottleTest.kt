package com.github.ketanbage282.composeratelimiter

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThrottleTest {
    private var now = 0L
    private val throttle = Throttle(500) { now }

    @Test
    fun dropsCallsInsideTheInterval() {
        assertTrue(throttle.tryAcquire())
        now = 499
        assertFalse(throttle.tryAcquire())
        now = 500
        assertTrue(throttle.tryAcquire())
    }
}
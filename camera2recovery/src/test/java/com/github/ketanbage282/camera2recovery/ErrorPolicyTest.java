package com.github.ketanbage282.camera2recovery;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ErrorPolicyTest {
    private final ErrorPolicy policy = new ErrorPolicy();

    @Test
    public void waitsWhenCameraIsInUse() {
        assertEquals(ErrorPolicy.Action.WAIT_FOR_AVAILABILITY,
                policy.onFailure(CameraFailure.IN_USE));
    }

    @Test
    public void backsOffThenStops() {
        long[] delays = {500, 1000, 2000, 4000, 8000};
        for (long delay : delays) {
            assertEquals(ErrorPolicy.Action.RETRY,
                    policy.onFailure(CameraFailure.DEVICE_ERROR));
            assertEquals(delay, policy.retryDelayMs());
        }
        assertEquals(ErrorPolicy.Action.STOP,
                policy.onFailure(CameraFailure.DEVICE_ERROR));
    }

    @Test
    public void stopsWhenDisabled() {
        assertEquals(ErrorPolicy.Action.STOP,
                policy.onFailure(CameraFailure.DISABLED));
    }
}
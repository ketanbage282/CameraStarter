package com.github.ketanbage282.camera2metrics;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class CameraMetricsTest {
    private long now;
    private final CameraMetrics metrics = new CameraMetrics(() -> now);

    @Test
    public void reportsPercentiles() {
        for (int ms = 1; ms <= 10; ms++) {
            metrics.start(CameraMetrics.Metric.OPEN);
            now += ms * 1_000_000L;
            metrics.stop(CameraMetrics.Metric.OPEN);
        }
        assertEquals(5, metrics.percentileMs(CameraMetrics.Metric.OPEN, 50));
        assertEquals(9, metrics.percentileMs(CameraMetrics.Metric.OPEN, 90));
    }

    @Test
    public void countsDroppedFrames() {
        metrics.onFrame(0, 33);
        metrics.onFrame(33, 33);
        metrics.onFrame(132, 33);
        assertEquals(2, metrics.droppedFrames());
    }
}
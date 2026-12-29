package com.github.ketanbage282.camera2metrics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;

public final class CameraMetrics {
    public enum Metric { OPEN, FIRST_FRAME, SHOT_TO_SHOT, RECOVERY }

    private final LongSupplier clockNs;
    private final Map<Metric, Long> started = new EnumMap<>(Metric.class);
    private final Map<Metric, List<Long>> samples = new EnumMap<>(Metric.class);
    private long lastFrameNs = -1;
    private long droppedFrames;

    public CameraMetrics() {
        this(System::nanoTime);
    }

    CameraMetrics(LongSupplier clockNs) {
        this.clockNs = clockNs;
    }

    public synchronized void start(Metric metric) {
        started.put(metric, clockNs.getAsLong());
    }

    /** Returns true if a sample was recorded. */
    public synchronized boolean stop(Metric metric) {
        Long begin = started.remove(metric);
        if (begin == null) return false;
        samples.computeIfAbsent(metric, k -> new ArrayList<>())
                .add((clockNs.getAsLong() - begin) / 1_000_000);
        return true;
    }

    public synchronized void cancel(Metric metric) {
        started.remove(metric);
    }

    /** Nearest-rank percentile in ms, or -1 if there are no samples. */
    public synchronized long percentileMs(Metric metric, int percentile) {
        List<Long> values = samples.get(metric);
        if (values == null) return -1;
        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int rank = (int) Math.ceil(percentile / 100.0 * sorted.size());
        return sorted.get(Math.max(rank, 1) - 1);
    }

    /** Estimates drops from the gap between sensor timestamps. */
    public synchronized void onFrame(long sensorTimestampNs, long frameDurationNs) {
        if (lastFrameNs >= 0 && frameDurationNs > 0) {
            long frames = Math.round(
                    (double) (sensorTimestampNs - lastFrameNs) / frameDurationNs);
            droppedFrames += Math.max(0, frames - 1);
        }
        lastFrameNs = sensorTimestampNs;
    }

    /** Call when the stream stops, so the pause isn't counted as drops. */
    public synchronized void onStreamStopped() {
        lastFrameNs = -1;
    }

    public synchronized long droppedFrames() {
        return droppedFrames;
    }
}
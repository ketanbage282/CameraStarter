package com.github.ketanbage282.camera2recovery;

final class ErrorPolicy {
    enum Action { WAIT_FOR_AVAILABILITY, RETRY, STOP }

    static final int MAX_ATTEMPTS = 5;
    private static final long BASE_DELAY_MS = 500;
    private static final long MAX_DELAY_MS = 8_000;

    private int attempts;

    Action onFailure(CameraFailure failure) {
        switch (failure) {
            case DISCONNECTED:
            case IN_USE:
            case MAX_CAMERAS_IN_USE:
                return Action.WAIT_FOR_AVAILABILITY;
            case DEVICE_ERROR:
            case SERVICE_ERROR:
            case CONFIGURE_FAILED:
                if (attempts >= MAX_ATTEMPTS) {
                    return Action.STOP;
                }
                attempts++;
                return Action.RETRY;
            default:
                return Action.STOP;
        }
    }

    /** Delay before the current retry: 500, 1000, 2000, 4000, 8000 ms. */
    long retryDelayMs() {
        int step = Math.max(0, attempts - 1);
        return Math.min(BASE_DELAY_MS << step, MAX_DELAY_MS);
    }

    /** Call when the camera becomes ACTIVE again. */
    void reset() {
        attempts = 0;
    }
}
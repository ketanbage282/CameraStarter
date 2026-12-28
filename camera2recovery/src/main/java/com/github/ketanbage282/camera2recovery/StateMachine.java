package com.github.ketanbage282.camera2recovery;

import java.util.EnumSet;

/** Not thread-safe: call only from the camera handler thread. */
final class StateMachine {
    private final StateListener listener;
    private CameraState state = CameraState.CLOSED;

    StateMachine(StateListener listener) {
        this.listener = listener;
    }

    CameraState state() {
        return state;
    }

    boolean moveTo(CameraState next) {
        if (!allowedFrom(state).contains(next)) {
            return false; // ignores late or duplicate camera callbacks
        }
        CameraState previous = state;
        state = next;
        listener.onStateChanged(previous, next);
        return true;
    }

    private static EnumSet<CameraState> allowedFrom(CameraState s) {
        switch (s) {
            case CLOSED:
                return EnumSet.of(CameraState.OPENING);
            case OPENING:
                return EnumSet.of(CameraState.ACTIVE, CameraState.RECOVERING,
                        CameraState.FAILED, CameraState.CLOSED);
            case ACTIVE:
                return EnumSet.of(CameraState.RECOVERING, CameraState.FAILED,
                        CameraState.CLOSED);
            case RECOVERING:
                return EnumSet.of(CameraState.OPENING, CameraState.FAILED,
                        CameraState.CLOSED);
            case FAILED:
                return EnumSet.of(CameraState.OPENING, CameraState.CLOSED);
            default:
                throw new IllegalStateException("Unknown state " + s);
        }
    }
}
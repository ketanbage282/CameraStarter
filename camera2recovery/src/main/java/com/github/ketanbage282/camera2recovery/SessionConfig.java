package com.github.ketanbage282.camera2recovery;

import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CaptureRequest;
import android.view.Surface;

import java.util.List;

public interface SessionConfig {
    List<Surface> surfaces();

    CaptureRequest repeatingRequest(CameraDevice device) throws CameraAccessException;

    /** Optional: override to receive per-frame results. */
    default CameraCaptureSession.CaptureCallback captureCallback() {
        return null;
    }
}
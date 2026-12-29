package com.github.ketanbage282.camera2recovery;

import android.annotation.SuppressLint;
import android.content.Context;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.os.Handler;
import android.os.HandlerThread;

/** StateListener is called on the camera thread. */
public final class RecoveringCamera implements AutoCloseable {
    private final CameraManager manager;
    private final String cameraId;
    private final SessionConfig config;
    private final StateMachine machine;
    private final ErrorPolicy policy = new ErrorPolicy();
    private final HandlerThread thread = new HandlerThread("camera2recovery");
    private final Handler handler;
    private final Runnable retry = this::open;

    // Touched only on the camera thread
    private CameraDevice device;
    private boolean running;
    private boolean waiting;
    private CameraFailure lastFailure;
    private int generation; // lets us ignore callbacks from closed devices

    private final CameraManager.AvailabilityCallback availability =
            new CameraManager.AvailabilityCallback() {
                @Override
                public void onCameraAvailable(String id) {
                    // At the max-cameras limit, any camera closing may free a slot
                    if (waiting && (id.equals(cameraId)
                            || lastFailure == CameraFailure.MAX_CAMERAS_IN_USE)) {
                        open();
                    }
                }
                @Override
                public void onCameraAccessPrioritiesChanged() {
                    if (waiting) open();
                }
            };

    public RecoveringCamera(Context context, String cameraId,
                            SessionConfig config, StateListener listener) {
        this.manager = context.getSystemService(CameraManager.class);
        this.cameraId = cameraId;
        this.config = config;
        this.machine = new StateMachine(listener);
        thread.start();
        handler = new Handler(thread.getLooper());
    }

    public void start() {
        handler.post(() -> {
            if (running) return;
            running = true;
            policy.reset();
            manager.registerAvailabilityCallback(availability, handler);
            open();
        });
    }

    public void stop() {
        handler.post(() -> {
            shutDown();
            machine.moveTo(CameraState.CLOSED);
        });
    }

    @Override
    public void close() {
        stop();
        thread.quitSafely();
    }

    @SuppressLint("MissingPermission") // SecurityException is handled
    private void open() {
        if (!running || !machine.moveTo(CameraState.OPENING)) return;
        waiting = false;
        int current = ++generation;
        try {
            manager.openCamera(cameraId, new CameraDevice.StateCallback() {
                @Override
                public void onOpened(CameraDevice camera) {
                    if (current != generation) {
                        camera.close();
                        return;
                    }
                    device = camera;
                    createSession(camera, current);
                }

                @Override
                public void onDisconnected(CameraDevice camera) {
                    camera.close();
                    if (current == generation) fail(CameraFailure.DISCONNECTED);
                }

                @Override
                public void onError(CameraDevice camera, int error) {
                    camera.close();
                    if (current == generation) fail(fromDeviceError(error));
                }
            }, handler);
        } catch (CameraAccessException e) {
            fail(fromException(e));
        } catch (SecurityException e) {
            fail(CameraFailure.NO_PERMISSION);
        }
    }

    @SuppressWarnings("deprecation") // the newer API needs API 28
    private void createSession(CameraDevice camera, int current) {
        try {
            camera.createCaptureSession(config.surfaces(),
                    new CameraCaptureSession.StateCallback() {
                        @Override
                        public void onConfigured(CameraCaptureSession session) {
                            if (current != generation) return;
                            try {
                                session.setRepeatingRequest(
                                        config.repeatingRequest(camera), config.captureCallback(), handler);
                                policy.reset();
                                machine.moveTo(CameraState.ACTIVE);
                            } catch (CameraAccessException e) {
                                fail(fromException(e));
                            } catch (IllegalStateException | IllegalArgumentException e) {
                                fail(CameraFailure.CONFIGURE_FAILED);
                            }
                        }

                        @Override
                        public void onConfigureFailed(CameraCaptureSession session) {
                            if (current == generation) fail(CameraFailure.CONFIGURE_FAILED);
                        }
                    }, handler);
        } catch (CameraAccessException e) {
            fail(fromException(e));
        } catch (IllegalStateException | IllegalArgumentException e) {
            fail(CameraFailure.CONFIGURE_FAILED);
        }
    }

    private void fail(CameraFailure failure) {
        closeDevice();
        lastFailure = failure;
        switch (policy.onFailure(failure)) {
            case WAIT_FOR_AVAILABILITY:
                waiting = true;
                machine.moveTo(CameraState.RECOVERING);
                break;
            case RETRY:
                machine.moveTo(CameraState.RECOVERING);
                handler.postDelayed(retry, policy.retryDelayMs());
                break;
            case STOP:
                shutDown();
                machine.moveTo(CameraState.FAILED);
                break;
        }
    }

    private void shutDown() {
        running = false;
        waiting = false;
        handler.removeCallbacks(retry);
        manager.unregisterAvailabilityCallback(availability);
        closeDevice();
    }

    private void closeDevice() {
        generation++;
        if (device != null) {
            device.close(); // also closes its session
            device = null;
        }
    }

    private static CameraFailure fromDeviceError(int error) {
        switch (error) {
            case CameraDevice.StateCallback.ERROR_CAMERA_IN_USE:
                return CameraFailure.IN_USE;
            case CameraDevice.StateCallback.ERROR_MAX_CAMERAS_IN_USE:
                return CameraFailure.MAX_CAMERAS_IN_USE;
            case CameraDevice.StateCallback.ERROR_CAMERA_DISABLED:
                return CameraFailure.DISABLED;
            case CameraDevice.StateCallback.ERROR_CAMERA_SERVICE:
                return CameraFailure.SERVICE_ERROR;
            default:
                return CameraFailure.DEVICE_ERROR;
        }
    }

    private static CameraFailure fromException(CameraAccessException e) {
        switch (e.getReason()) {
            case CameraAccessException.CAMERA_IN_USE:
                return CameraFailure.IN_USE;
            case CameraAccessException.MAX_CAMERAS_IN_USE:
                return CameraFailure.MAX_CAMERAS_IN_USE;
            case CameraAccessException.CAMERA_DISABLED:
                return CameraFailure.DISABLED;
            case CameraAccessException.CAMERA_DISCONNECTED:
                return CameraFailure.DISCONNECTED;
            default:
                return CameraFailure.DEVICE_ERROR;
        }
    }
}
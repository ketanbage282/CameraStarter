package com.github.ketanbage282.camera2recovery.demo;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.CaptureResult;
import android.hardware.camera2.TotalCaptureResult;
import android.os.Bundle;
import android.util.Log;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.widget.TextView;

import com.github.ketanbage282.camera2metrics.CameraMetrics;
import com.github.ketanbage282.camera2metrics.CameraMetrics.Metric;
import com.github.ketanbage282.camera2recovery.CameraState;
import com.github.ketanbage282.camera2recovery.RecoveringCamera;
import com.github.ketanbage282.camera2recovery.SessionConfig;

import java.util.Collections;
import java.util.List;

public class MainActivity extends Activity implements SurfaceHolder.Callback {
    private final CameraMetrics metrics = new CameraMetrics();
    private RecoveringCamera camera;
    private SurfaceHolder holder;
    private boolean surfaceReady;
    private boolean started;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        TextView stateView = findViewById(R.id.state);
        SurfaceView preview = findViewById(R.id.preview);
        holder = preview.getHolder();
        holder.setFixedSize(1280, 720);
        holder.addCallback(this);

        SessionConfig config = new SessionConfig() {
            @Override
            public List<Surface> surfaces() {
                return Collections.singletonList(holder.getSurface());
            }

            @Override
            public CaptureRequest repeatingRequest(CameraDevice device)
                    throws CameraAccessException {
                CaptureRequest.Builder builder =
                        device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
                builder.addTarget(holder.getSurface());
                return builder.build();
            }

            @Override
            public CameraCaptureSession.CaptureCallback captureCallback() {
                return new CameraCaptureSession.CaptureCallback() {
                    @Override
                    public void onCaptureCompleted(CameraCaptureSession session,
                                                   CaptureRequest request, TotalCaptureResult result) {
                        if (metrics.stop(Metric.FIRST_FRAME)) {
                            Log.d("RecoveryDemo", "first frame ms="
                                    + metrics.percentileMs(Metric.FIRST_FRAME, 50));
                        }
                        Long time = result.get(CaptureResult.SENSOR_TIMESTAMP);
                        Long duration = result.get(CaptureResult.SENSOR_FRAME_DURATION);
                        if (time != null && duration != null) {
                            metrics.onFrame(time, duration);
                        }
                    }
                };
            }
        };

        camera = new RecoveringCamera(this, "0", config, (from, to) -> {
            if (to == CameraState.OPENING) {
                metrics.start(Metric.OPEN);
                metrics.start(Metric.FIRST_FRAME);
            }
            if (from == CameraState.ACTIVE && to == CameraState.RECOVERING) {
                metrics.start(Metric.RECOVERY);
            }
            if (to == CameraState.ACTIVE) {
                metrics.stop(Metric.OPEN);
                metrics.stop(Metric.RECOVERY);
            } else {
                metrics.onStreamStopped();
            }
            if (to == CameraState.CLOSED || to == CameraState.FAILED) {
                metrics.cancel(Metric.RECOVERY);
            }
            String text = to.name()
                    + "\nopen p50: " + metrics.percentileMs(Metric.OPEN, 50) + " ms"
                    + "\nrecovery p50: " + metrics.percentileMs(Metric.RECOVERY, 50) + " ms"
                    + "\ndropped: " + metrics.droppedFrames();
            Log.d("RecoveryDemo", from + " -> " + text.replace('\n', ' '));
            runOnUiThread(() -> stateView.setText(text));
        });

        if (!hasPermission()) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, 1);
        }
    }

    private boolean hasPermission() {
        return checkSelfPermission(Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void startIfReady() {
        if (started && surfaceReady && hasPermission()) camera.start();
    }

    @Override
    protected void onStart() {
        super.onStart();
        started = true;
        startIfReady();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        startIfReady();
    }

    @Override
    protected void onStop() {
        started = false;
        camera.stop();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        camera.close();
        super.onDestroy();
    }

    @Override
    public void surfaceCreated(SurfaceHolder h) { }

    @Override
    public void surfaceChanged(SurfaceHolder h, int format, int width, int height) {
        if (width == 1280 && height == 720) {
            surfaceReady = true;
            startIfReady();
        }
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder h) {
        surfaceReady = false;
        camera.stop();
    }
}
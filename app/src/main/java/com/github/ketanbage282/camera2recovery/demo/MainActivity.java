package com.github.ketanbage282.camera2recovery.demo;

import android.Manifest;
import android.content.pm.PackageManager;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CaptureRequest;
import android.os.Bundle;
import android.util.Log;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.widget.TextView;
import android.app.Activity;

import com.github.ketanbage282.camera2recovery.RecoveringCamera;
import com.github.ketanbage282.camera2recovery.SessionConfig;

import java.util.Collections;
import java.util.List;

public class MainActivity extends Activity implements SurfaceHolder.Callback {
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
        };

        camera = new RecoveringCamera(this, "0", config, (from, to) -> {
            Log.d("RecoveryDemo", from + " -> " + to);
            runOnUiThread(() -> stateView.setText(to.name()));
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

    // onStop, not onPause: in split screen a paused app is still visible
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
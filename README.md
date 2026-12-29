# camera2recovery

A small Java library that recovers an Android Camera2 session after
disconnects and errors.

## What it does
- Waits for the camera to become available when another app takes it
- Retries device, service and configuration errors with backoff (up to 5 times)
- Stops and reports failure when the camera is disabled or permission is missing
- Reports state: CLOSED, OPENING, ACTIVE, RECOVERING, FAILED

## Usage
```java
RecoveringCamera camera = new RecoveringCamera(context, "0", config,
        (from, to) -> Log.d("Camera", from + " -> " + to));

camera.start();  // after permission is granted and the surface is ready
camera.stop();   // in onStop
camera.close();  // in onDestroy
```
`config` implements `SessionConfig`: your output surfaces and repeating request.
The listener is called on the camera thread. See the `app` module for a full demo.

## Requirements
Android 8.0 (API 26) or newer, and the CAMERA permission.

## Status
Tested on a Pixel 8 emulator only, not yet on a physical device.
Unit tests cover the retry policy.

## Installation
```kotlin
// settings.gradle.kts
maven { url = uri("https://jitpack.io") }

// app/build.gradle.kts
implementation("com.github.ketanbage282.CameraStarter:camera2recovery:v0.2.0")
```
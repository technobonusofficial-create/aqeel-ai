package com.cybertitanium.myra;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.*;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.os.*;
import android.util.Size;
import android.view.Surface;
import android.view.TextureView;
import java.io.ByteArrayOutputStream;
import java.util.Collections;

/**
 * Live Camera2 viewfinder backed by TextureView (COMPATIBLE mode) with zero-stretch
 * center-crop transform, back/front flip, active torch control, and periodic JPEG frames
 * for Gemini Live Neural Lens vision.
 */
final class CameraVision implements AutoCloseable {
    interface Listener {
        void frame(byte[] bytes);
        void error();
        default void onCameraStateChanged(boolean frontFacing, boolean torchOn) {}
    }

    private final Context app;
    private final Listener listener;
    private final CameraManager manager;
    private final HandlerThread thread = new HandlerThread("aqeel-camera");
    private final Handler handler;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private volatile boolean closed;
    private volatile boolean frontFacing;
    private volatile boolean torchOn;
    private volatile TextureView targetView;
    private volatile int openSeq;

    private CameraDevice device;
    private CameraCaptureSession session;
    private Surface previewSurface;
    private CaptureRequest.Builder previewBuilder;
    private Size previewSize = new Size(640, 480);
    private int sensorOrientation = 90;
    private int openToken;

    private final Runnable framePump = new Runnable() {
        @Override
        public void run() {
            if (closed) return;
            TextureView tv = targetView;
            if (tv != null && tv.isAvailable() && session != null) {
                try {
                    Bitmap snap = tv.getBitmap(480, 360);
                    if (snap != null) {
                        handler.post(() -> {
                            try {
                                if (!closed) {
                                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                                    snap.compress(Bitmap.CompressFormat.JPEG, 68, out);
                                    listener.frame(out.toByteArray());
                                }
                            } catch (Exception ignored) {
                            } finally {
                                snap.recycle();
                            }
                        });
                    }
                } catch (Exception ignored) {}
            }
            ui.postDelayed(this, 1050L);
        }
    };

    CameraVision(Context c, TextureView initialView, Listener l) {
        this.app = c.getApplicationContext();
        this.listener = l;
        this.manager = app.getSystemService(CameraManager.class);
        thread.start();
        this.handler = new Handler(thread.getLooper());
        attachTextureView(initialView);
        ui.postDelayed(framePump, 900L);
    }

    boolean isFrontFacing() { return frontFacing; }
    boolean isTorchOn() { return torchOn; }

    void attachTextureView(TextureView tv) {
        if (closed) return;
        this.targetView = tv;
        if (tv == null) return;
        tv.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override public void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height) {
                if (tv == targetView && !closed) openCamera();
            }
            @Override public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height) {
                if (tv == targetView && !closed) applyCenterCropTransform(tv, width, height);
            }
            @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
                if (tv == targetView) {
                    closeSessionOnly();
                }
                return true;
            }
            @Override public void onSurfaceTextureUpdated(SurfaceTexture surface) {}
        });
        if (tv.isAvailable()) {
            openCamera();
        }
    }

    void flipCamera() {
        if (closed) return;
        frontFacing = !frontFacing;
        if (frontFacing) torchOn = false;
        openCamera();
        listener.onCameraStateChanged(frontFacing, torchOn);
    }

    boolean toggleTorch() {
        if (closed || frontFacing || previewBuilder == null || session == null) {
            if (frontFacing) torchOn = false;
            listener.onCameraStateChanged(frontFacing, torchOn);
            return torchOn;
        }
        torchOn = !torchOn;
        handler.post(() -> {
            if (closed || session == null || previewBuilder == null) return;
            try {
                previewBuilder.set(CaptureRequest.FLASH_MODE,
                        torchOn ? CaptureRequest.FLASH_MODE_TORCH : CaptureRequest.FLASH_MODE_OFF);
                session.setRepeatingRequest(previewBuilder.build(), null, handler);
            } catch (Exception ignored) {}
        });
        listener.onCameraStateChanged(frontFacing, torchOn);
        return torchOn;
    }

    private void openCamera() {
        if (closed || manager == null) return;
        final int seq = ++openSeq;
        final TextureView tv = targetView;
        if (tv == null || !tv.isAvailable()) return;
        handler.post(() -> {
            if (closed || seq != openSeq) return;
            closeDeviceAndSessionOnCameraThread();
            try {
                String chosen = findCameraId(frontFacing);
                if (chosen == null) {
                    chosen = findCameraId(!frontFacing);
                    if (chosen != null) frontFacing = !frontFacing;
                }
                if (chosen == null) throw new IllegalStateException("No camera found");

                CameraCharacteristics ch = manager.getCameraCharacteristics(chosen);
                Integer orient = ch.get(CameraCharacteristics.SENSOR_ORIENTATION);
                sensorOrientation = orient == null ? 90 : orient;
                StreamConfigurationMap map = ch.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
                previewSize = choosePreviewSize(map != null ? map.getOutputSizes(SurfaceTexture.class) : null);

                openToken = seq;
                manager.openCamera(chosen, new CameraDevice.StateCallback() {
                    @Override public void onOpened(CameraDevice d) {
                        if (closed || seq != openSeq) { d.close(); return; }
                        device = d;
                        startPreviewSession(d, seq);
                    }
                    @Override public void onDisconnected(CameraDevice d) {
                        d.close();
                        if (seq == openSeq) fail();
                    }
                    @Override public void onError(CameraDevice d, int error) {
                        d.close();
                        if (seq == openSeq) fail();
                    }
                }, handler);
            } catch (Exception e) {
                fail();
            }
        });
    }

    private void startPreviewSession(CameraDevice d, int seq) {
        try {
            TextureView tv = targetView;
            SurfaceTexture st = tv != null ? tv.getSurfaceTexture() : null;
            if (st == null || closed || seq != openSeq) return;
            st.setDefaultBufferSize(previewSize.getWidth(), previewSize.getHeight());
            if (previewSurface != null) {
                try { previewSurface.release(); } catch (Exception ignored) {}
            }
            previewSurface = new Surface(st);
            ui.post(() -> {
                if (!closed && tv == targetView) {
                    applyCenterCropTransform(tv, tv.getWidth(), tv.getHeight());
                    listener.onCameraStateChanged(frontFacing, torchOn);
                }
            });

            previewBuilder = d.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            previewBuilder.addTarget(previewSurface);
            previewBuilder.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
            previewBuilder.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON);
            previewBuilder.set(CaptureRequest.FLASH_MODE,
                    (!frontFacing && torchOn) ? CaptureRequest.FLASH_MODE_TORCH : CaptureRequest.FLASH_MODE_OFF);

            d.createCaptureSession(Collections.singletonList(previewSurface), new CameraCaptureSession.StateCallback() {
                @Override public void onConfigured(CameraCaptureSession s) {
                    if (closed || seq != openSeq) { s.close(); return; }
                    session = s;
                    try {
                        s.setRepeatingRequest(previewBuilder.build(), null, handler);
                    } catch (Exception e) {
                        fail();
                    }
                }
                @Override public void onConfigureFailed(CameraCaptureSession s) {
                    if (seq == openSeq) fail();
                }
            }, handler);
        } catch (Exception e) {
            fail();
        }
    }

    private String findCameraId(boolean wantFront) throws CameraAccessException {
        int desired = wantFront ? CameraCharacteristics.LENS_FACING_FRONT : CameraCharacteristics.LENS_FACING_BACK;
        for (String id : manager.getCameraIdList()) {
            Integer facing = manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING);
            if (facing != null && facing == desired) return id;
        }
        return null;
    }

    private Size choosePreviewSize(Size[] sizes) {
        if (sizes == null || sizes.length == 0) return new Size(640, 480);
        Size best = sizes[0];
        int bestDiff = Integer.MAX_VALUE;
        for (Size s : sizes) {
            if (s.getWidth() > 1280 || s.getHeight() > 960) continue;
            int diff = Math.abs(s.getWidth() - 960) + Math.abs(s.getHeight() - 720);
            if (diff < bestDiff) {
                bestDiff = diff;
                best = s;
            }
        }
        return best;
    }

    /** Zero-stretch FILL_CENTER transform for TextureView inside rounded glass containers. */
    private void applyCenterCropTransform(TextureView tv, int viewW, int viewH) {
        if (viewW <= 0 || viewH <= 0 || previewSize.getWidth() <= 0 || previewSize.getHeight() <= 0) return;
        int rot = tv.getDisplay() != null ? tv.getDisplay().getRotation() : 0;
        boolean swap = (sensorOrientation == 90 || sensorOrientation == 270);
        float bufW = swap ? previewSize.getHeight() : previewSize.getWidth();
        float bufH = swap ? previewSize.getWidth() : previewSize.getHeight();
        if (rot == android.view.Surface.ROTATION_90 || rot == android.view.Surface.ROTATION_270) {
            float tmp = bufW;
            bufW = bufH;
            bufH = tmp;
        }
        float scale = Math.max(viewW / bufW, viewH / bufH);
        float scaledW = bufW * scale;
        float scaledH = bufH * scale;
        Matrix m = new Matrix();
        m.setScale(scaledW / viewW, scaledH / viewH, viewW * 0.5f, viewH * 0.5f);
        if (rot == android.view.Surface.ROTATION_90 || rot == android.view.Surface.ROTATION_270) {
            m.postRotate(rot == android.view.Surface.ROTATION_90 ? 270f : 90f, viewW * 0.5f, viewH * 0.5f);
        }
        tv.setTransform(m);
    }

    private void closeSessionOnly() {
        handler.post(this::closeDeviceAndSessionOnCameraThread);
    }

    private void closeDeviceAndSessionOnCameraThread() {
        try { if (session != null) session.close(); } catch (Exception ignored) {}
        session = null;
        try { if (device != null) device.close(); } catch (Exception ignored) {}
        device = null;
        try { if (previewSurface != null) previewSurface.release(); } catch (Exception ignored) {}
        previewSurface = null;
        previewBuilder = null;
    }

    private void fail() {
        if (!closed) {
            close();
            ui.post(listener::error);
        }
    }

    @Override
    public synchronized void close() {
        if (closed) return;
        closed = true;
        ui.removeCallbacks(framePump);
        targetView = null;
        handler.post(() -> {
            closeDeviceAndSessionOnCameraThread();
            thread.quitSafely();
        });
    }
}

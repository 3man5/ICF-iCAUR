package dev.icarv27.starplus;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Matrix;
import android.graphics.PixelFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.Collections;

/** Floating custom camera overlay: rounded, drag to move, drag sides to resize, X to close. */
public class CameraOverlay {
    public static final String KEY_CAMERA_ID = "camera_overlay_id";
    public static final String DEFAULT_CAMERA_ID = "10";
    private static final String KEY_X = "cam_x", KEY_Y = "cam_y";
    private static final String KEY_W = "cam_w", KEY_H = "cam_h";

    private final Context ctx;
    private final Handler main = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private FrameLayout root;
    private WindowManager.LayoutParams lp;
    private TextureView texture;
    private TextView status;
    private float zoom = 1f, panX = 0f, panY = 0f;
    private boolean flipped = false, maximized = false, configSaved = false;
    private int savedX, savedY, savedW, savedH;
    private TextView maxBtn, flipBtn, closeBtn, hintView;
    private final Runnable hideControls = () -> setControlsVisible(false);
    private CameraDevice camera;
    private CameraCaptureSession session;

    public CameraOverlay(Context ctx) { this.ctx = ctx.getApplicationContext(); }

    public boolean isShowing() { return root != null; }

    public void toggle() { if (isShowing()) hide(); else show(); }

    private SharedPreferences prefs() {
        return ctx.getSharedPreferences(StarService.PREFS, Context.MODE_PRIVATE);
    }

    private int dp(float v) {
        return (int) (v * ctx.getResources().getDisplayMetrics().density);
    }

    public void show() {
        main.post(() -> {
            if (root != null) return;
            if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(ctx)) {
                StarService.log("camera overlay: overlay permission not granted");
                if (StarService.instance != null)
                    StarService.instance.showPopup("Grant overlay permission for camera");
                return;
            }
            wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
            int sw = ctx.getResources().getDisplayMetrics().widthPixels;
            int sh = ctx.getResources().getDisplayMetrics().heightPixels;
            int w = prefs().getInt(KEY_W, (int) (sw * 0.45f));
            int h = prefs().getInt(KEY_H, (int) (sh * 0.45f));
            int x = prefs().getInt(KEY_X, (sw - w) / 2);
            int y = prefs().getInt(KEY_Y, (sh - h) / 2);

            root = new FrameLayout(ctx);
            root.setBackgroundColor(Color.BLACK);
            final float radius = dp(24);
            root.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
                }
            });
            root.setClipToOutline(true);
            root.setElevation(dp(12));

            texture = new TextureView(ctx);
            root.addView(texture, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT));

            status = new TextView(ctx);
            status.setTextColor(Color.WHITE);
            status.setTextSize(15);
            status.setGravity(Gravity.CENTER);
            status.setPadding(dp(16), dp(16), dp(16), dp(16));
            root.addView(status, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT));

            TextView close = new TextView(ctx);
            closeBtn = close;
            close.setText("✕");
            close.setTextColor(Color.WHITE);
            close.setTextSize(22);
            close.setGravity(Gravity.CENTER);
            close.setBackgroundColor(Color.argb(160, 0, 0, 0));
            close.setContentDescription("Close camera overlay");
            FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(dp(52), dp(52));
            clp.gravity = Gravity.TOP | Gravity.END;
            clp.setMargins(0, dp(10), dp(10), 0);
            root.addView(close, clp);
            close.setOnClickListener(v -> hide());

            TextView flip = new TextView(ctx);
            flipBtn = flip;
            flip.setText("\u21c4");
            flip.setTextColor(Color.WHITE);
            flip.setTextSize(22);
            flip.setGravity(Gravity.CENTER);
            flip.setBackgroundColor(Color.argb(160, 0, 0, 0));
            flip.setContentDescription("Flip camera feed");
            FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(dp(52), dp(52));
            flp.gravity = Gravity.TOP | Gravity.START;
            flp.setMargins(dp(10), dp(10), 0, 0);
            root.addView(flip, flp);
            flip.setOnClickListener(v -> {
                flipped = !flipped;
                configSaved = false;
                showControlsTemporarily();
                // Not persisted until double-tap save, like zoom/pan.
                applyTransform();
                StarService.log("camera overlay flip=" + flipped);
            });

            maxBtn = new TextView(ctx);
            maxBtn.setText("\u26f6");
            maxBtn.setTextColor(Color.WHITE);
            maxBtn.setTextSize(22);
            maxBtn.setGravity(Gravity.CENTER);
            maxBtn.setBackgroundColor(Color.argb(160, 0, 0, 0));
            maxBtn.setContentDescription("Maximize camera overlay");
            FrameLayout.LayoutParams mlp = new FrameLayout.LayoutParams(dp(52), dp(52));
            mlp.gravity = Gravity.TOP | Gravity.END;
            mlp.setMargins(0, dp(10), dp(72), 0);
            root.addView(maxBtn, mlp);
            maxBtn.setOnClickListener(v -> toggleMaximize());

            TextView hint = new TextView(ctx);
            hintView = hint;
            hint.setText("Double-tap zoom, adjust, double-tap save \u2022 then drag to move");
            hint.setTextColor(Color.argb(200, 255, 255, 255));
            hint.setTextSize(12);
            hint.setGravity(Gravity.CENTER);
            hint.setBackgroundColor(Color.argb(120, 0, 0, 0));
            FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
            hlp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            hlp.setMargins(0, 0, 0, dp(8));
            root.addView(hint, hlp);

            lp = new WindowManager.LayoutParams(w, h,
                    Build.VERSION.SDK_INT >= 26
                            ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                            : WindowManager.LayoutParams.TYPE_PHONE,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT);
            flipped = prefs().getBoolean("cam_flip", false);
            zoom = prefs().getFloat("cam_zoom", 1f);
            panX = prefs().getFloat("cam_pan_x", 0f);
            panY = prefs().getFloat("cam_pan_y", 0f);
            maximized = false;
            // Restored zoom is already-saved config: drag moves overlay.
            configSaved = zoom > 1f;
            lp.gravity = Gravity.TOP | Gravity.START;
            lp.x = x; lp.y = y;
            clampGeometry();
            installTouch();
            try {
                wm.addView(root, lp);
                root.post(this::applyTransform);
                showControlsTemporarily();
                StarService.log("camera overlay shown " + w + "x" + h + " at " + x + "," + y);
            } catch (Exception e) {
                StarService.log("camera overlay addView failed: " + e);
                root = null;
                return;
            }
            texture.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
                @Override public void onSurfaceTextureAvailable(SurfaceTexture st, int wd, int ht) {
                    openCamera(st);
                }
                @Override public void onSurfaceTextureSizeChanged(SurfaceTexture st, int wd, int ht) {}
                @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
                    closeCamera(); return true;
                }
                @Override public void onSurfaceTextureUpdated(SurfaceTexture st) {}
            });
            if (texture.isAvailable()) openCamera(texture.getSurfaceTexture());
        });
    }

    private void setControlsVisible(boolean show) {
        if (closeBtn != null) closeBtn.setVisibility(show ? View.VISIBLE : View.GONE);
        if (maxBtn != null) maxBtn.setVisibility(show ? View.VISIBLE : View.GONE);
        if (hintView != null) hintView.setVisibility(show ? View.VISIBLE : View.GONE);
        // Flip only appears after the first double-tap (zoom/edit mode).
        if (flipBtn != null) flipBtn.setVisibility(
                show && zoom > 1f ? View.VISIBLE : View.GONE);
    }

    private void showControlsTemporarily() {
        setControlsVisible(true);
        main.removeCallbacks(hideControls);
        main.postDelayed(hideControls, 3500);
    }

    private void applyTransform() {
        if (texture == null || lp == null) return;
        zoom = Math.max(1f, Math.min(6f, zoom));
        float maxPanX = lp.width * (zoom - 1f) / 2f;
        float maxPanY = lp.height * (zoom - 1f) / 2f;
        panX = Math.max(-maxPanX, Math.min(maxPanX, panX));
        panY = Math.max(-maxPanY, Math.min(maxPanY, panY));
        Matrix m = new Matrix();
        float cx = lp.width / 2f, cy = lp.height / 2f;
        m.postScale(flipped ? -zoom : zoom, zoom, cx, cy);
        m.postTranslate(flipped ? -panX : panX, panY);
        texture.setTransform(m);
    }

    private void saveConfig() {
        boolean ok = prefs().edit()
                .putFloat("cam_zoom", zoom)
                .putFloat("cam_pan_x", panX).putFloat("cam_pan_y", panY)
                .putBoolean("cam_flip", flipped)
                .putInt(KEY_X, maximized ? savedX : lp.x)
                .putInt(KEY_Y, maximized ? savedY : lp.y)
                .putInt(KEY_W, maximized ? savedW : lp.width)
                .putInt(KEY_H, maximized ? savedH : lp.height)
                .commit();
        configSaved = ok;
        StarService.log("camera overlay config saved=" + ok + " zoom=" + zoom
                + " pan=" + panX + "," + panY + " flip=" + flipped);
        if (StarService.instance != null)
            StarService.instance.showPopup(ok ? "Camera config saved"
                    : "Camera config save failed");
    }

    /** Persist only an explicit reset; edits wait for double-tap save. */
    private void saveResetState() {
        prefs().edit().putFloat("cam_zoom", zoom)
                .putFloat("cam_pan_x", panX).putFloat("cam_pan_y", panY)
                .putBoolean("cam_flip", flipped).apply();
    }

    /** Keep enough of the overlay on screen that its controls stay reachable,
     *  and recover geometry saved off-screen by an earlier build. */
    private void clampGeometry() {
        if (lp == null) return;
        int sw = ctx.getResources().getDisplayMetrics().widthPixels;
        int sh = ctx.getResources().getDisplayMetrics().heightPixels;
        lp.width = Math.max(dp(220), Math.min(sw, lp.width));
        lp.height = Math.max(dp(150), Math.min(sh, lp.height));
        int keepX = Math.min(dp(72), lp.width);
        int keepY = Math.min(dp(72), lp.height);
        lp.x = Math.max(-(lp.width - keepX), Math.min(sw - keepX, lp.x));
        lp.y = Math.max(-(lp.height - keepY), Math.min(sh - keepY, lp.y));
    }

    private void toggleMaximize() {
        if (root == null || wm == null) return;
        int sw = ctx.getResources().getDisplayMetrics().widthPixels;
        int sh = ctx.getResources().getDisplayMetrics().heightPixels;
        if (!maximized) {
            savedX = lp.x; savedY = lp.y; savedW = lp.width; savedH = lp.height;
            lp.x = 0; lp.y = 0; lp.width = sw; lp.height = sh;
            maximized = true;
            if (maxBtn != null) maxBtn.setText("\u29c9");
        } else {
            lp.x = savedX; lp.y = savedY; lp.width = savedW; lp.height = savedH;
            clampGeometry();
            maximized = false;
            // Restored zoom is already-saved config: drag moves overlay.
            configSaved = zoom > 1f;
            if (maxBtn != null) maxBtn.setText("\u26f6");
            prefs().edit().putInt(KEY_X, lp.x).putInt(KEY_Y, lp.y)
                    .putInt(KEY_W, lp.width).putInt(KEY_H, lp.height).apply();
        }
        try { wm.updateViewLayout(root, lp); } catch (Exception ignored) {}
        root.post(this::applyTransform);
        showControlsTemporarily();
        StarService.log("camera overlay maximized=" + maximized);
    }

    private void installTouch() {
        final GestureDetector gestures = new GestureDetector(ctx,
                new GestureDetector.SimpleOnGestureListener() {
                    @Override public boolean onDoubleTap(MotionEvent e) {
                        if (maximized) {
                            // Full screen: double-tap returns to normal size.
                            toggleMaximize();
                            showControlsTemporarily();
                            StarService.log("camera overlay double-tap exit fullscreen");
                            return true;
                        }
                        if (zoom <= 1f) {
                            // First double-tap: zoom in to tapped point.
                            float target = 2f;
                            panX += (lp.width / 2f - e.getX()) * (target - 1f);
                            panY += (lp.height / 2f - e.getY()) * (target - 1f);
                            zoom = target;
                            configSaved = false;
                            applyTransform();
                            showControlsTemporarily();
                            StarService.log("camera overlay zoom=" + zoom
                                    + " (double-tap again to save config)");
                        } else if (!configSaved) {
                            // Double-tap again: save the whole config.
                            saveConfig();
                            showControlsTemporarily();
                        } else {
                            // Third double-tap: reset view (incl. flip, whose
                            // button hides at 1x and could not be undone).
                            zoom = 1f; panX = 0; panY = 0; flipped = false;
                            configSaved = false;
                            applyTransform();
                            saveResetState();
                            showControlsTemporarily();
                            StarService.log("camera overlay view reset");
                        }
                        return true;
                    }
                });
        final ScaleGestureDetector scaler = new ScaleGestureDetector(ctx,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override public boolean onScale(ScaleGestureDetector d) {
                        configSaved = false;
                        zoom *= d.getScaleFactor();
                        if (zoom <= 1f) { zoom = 1f; panX = 0; panY = 0; }
                        applyTransform();
                        return true;
                    }
                    @Override public void onScaleEnd(ScaleGestureDetector d) {
                        showControlsTemporarily();
                        StarService.log("camera overlay zoom=" + zoom);
                    }
                });
        root.setOnTouchListener(new View.OnTouchListener() {
            private float downX, downY, lastX, lastY;
            private int startX, startY, startW, startH, mode; // 0 move/pan,1 left,2 right,3 top,4 bottom,5 corner
            @Override public boolean onTouch(View v, MotionEvent e) {
                gestures.onTouchEvent(e);
                scaler.onTouchEvent(e);
                if (e.getPointerCount() > 1) return true;
                int edge = dp(28);
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        // Any touch on the overlay brings the auto-hidden
                        // buttons and hint back (flip only while zoomed).
                        showControlsTemporarily();
                        downX = lastX = e.getRawX(); downY = lastY = e.getRawY();
                        startX = lp.x; startY = lp.y; startW = lp.width; startH = lp.height;
                        float lx = e.getX(), ly = e.getY();
                        boolean l = lx < edge, r = lx > lp.width - edge;
                        boolean t = ly < edge, b = ly > lp.height - edge;
                        mode = maximized ? 0 : (r && b) ? 5 : l ? 1 : r ? 2 : t ? 3 : b ? 4 : 0;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int dx = (int) (e.getRawX() - downX);
                        int dy = (int) (e.getRawY() - downY);
                        int minW = dp(220), minH = dp(150);
                        if (mode == 0 && zoom > 1f && !configSaved) {
                            // Editing (not saved yet): drag pans the feed.
                            panX += e.getRawX() - lastX;
                            panY += e.getRawY() - lastY;
                            applyTransform();
                        } else if (mode == 0 && !maximized) {
                            // Saved (or 1x): drag moves the overlay itself.
                            lp.x = startX + dx; lp.y = startY + dy;
                        }
                        if (mode == 1) {
                            int nw = Math.max(minW, startW - dx);
                            lp.x = startX + (startW - nw); lp.width = nw;
                        }
                        if (mode == 2 || mode == 5) lp.width = Math.max(minW, startW + dx);
                        if (mode == 3) {
                            int nh = Math.max(minH, startH - dy);
                            lp.y = startY + (startH - nh); lp.height = nh;
                        }
                        if (mode == 4 || mode == 5) lp.height = Math.max(minH, startH + dy);
                        if (!maximized) clampGeometry();
                        lastX = e.getRawX(); lastY = e.getRawY();
                        try { wm.updateViewLayout(root, lp); } catch (Exception ignored) {}
                        if (mode != 0) applyTransform();
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (!maximized) {
                            prefs().edit().putInt(KEY_X, lp.x).putInt(KEY_Y, lp.y)
                                    .putInt(KEY_W, lp.width).putInt(KEY_H, lp.height).apply();
                        }
                        // Zoom/pan/flip persist only on double-tap save.
                        return true;
                }
                return false;
            }
        });
    }

    private void openCamera(final SurfaceTexture st) {
        try {
            CameraManager cm = (CameraManager) ctx.getSystemService(Context.CAMERA_SERVICE);
            String[] ids = cm.getCameraIdList();
            StarService.log("camera overlay: cameras=" + java.util.Arrays.toString(ids));
            if (ids.length == 0) {
                status.setText("No camera exposed to apps on this car.\n"
                        + "The panoramic cameras may not be available via Camera2.");
                return;
            }
            String want = prefs().getString(KEY_CAMERA_ID, DEFAULT_CAMERA_ID);
            String id = ids[0];
            for (String c : ids) if (c.equals(want)) id = c;
            status.setText("Opening camera " + id + "...");
            final String chosen = id;
            cm.openCamera(id, new CameraDevice.StateCallback() {
                @Override public void onOpened(CameraDevice device) {
                    camera = device;
                    try {
                        int bw = 1920, bh = 1080;
                        try {
                            android.hardware.camera2.params.StreamConfigurationMap map =
                                    new CameraManagerHolder(ctx).map(chosen);
                            if (map != null) {
                                android.util.Size[] sizes = map.getOutputSizes(
                                        android.graphics.SurfaceTexture.class);
                                long best = 0;
                                for (android.util.Size z : sizes) {
                                    long px = (long) z.getWidth() * z.getHeight();
                                    if (px > best && z.getWidth() <= 3840) {
                                        best = px; bw = z.getWidth(); bh = z.getHeight();
                                    }
                                }
                            }
                        } catch (Exception ignored) {}
                        st.setDefaultBufferSize(bw, bh);
                        StarService.log("camera overlay preview " + bw + "x" + bh);
                        final Surface surface = new Surface(st);
                        device.createCaptureSession(Collections.singletonList(surface),
                                new CameraCaptureSession.StateCallback() {
                                    @Override public void onConfigured(CameraCaptureSession s) {
                                        session = s;
                                        try {
                                            CaptureRequest.Builder b = device.createCaptureRequest(
                                                    CameraDevice.TEMPLATE_PREVIEW);
                                            b.addTarget(surface);
                                            try {
                                                b.set(CaptureRequest.EDGE_MODE,
                                                        CaptureRequest.EDGE_MODE_HIGH_QUALITY);
                                                b.set(CaptureRequest.NOISE_REDUCTION_MODE,
                                                        CaptureRequest.NOISE_REDUCTION_MODE_HIGH_QUALITY);
                                                b.set(CaptureRequest.CONTROL_AE_MODE,
                                                        CaptureRequest.CONTROL_AE_MODE_ON);
                                                b.set(CaptureRequest.CONTROL_AF_MODE,
                                                        CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO);
                                            } catch (Exception ignored) {}
                                            s.setRepeatingRequest(b.build(), null, main);
                                            main.post(() -> status.setText(""));
                                            StarService.log("camera overlay: previewing " + chosen);
                                        } catch (Exception e) {
                                            StarService.log("camera overlay request failed: " + e);
                                        }
                                    }
                                    @Override public void onConfigureFailed(CameraCaptureSession s) {
                                        main.post(() -> status.setText(
                                                "Camera " + chosen + " configure failed"));
                                        StarService.log("camera overlay configure failed " + chosen);
                                    }
                                }, main);
                    } catch (Exception e) {
                        StarService.log("camera overlay session failed: " + e);
                        main.post(() -> status.setText("Camera error: " + e.getMessage()));
                    }
                }
                @Override public void onDisconnected(CameraDevice device) {
                    device.close(); camera = null;
                    StarService.log("camera overlay disconnected");
                }
                @Override public void onError(CameraDevice device, int error) {
                    device.close(); camera = null;
                    StarService.log("camera overlay error " + error);
                    main.post(() -> status.setText("Camera error " + error
                            + "\nTry another camera in Settings > Camera overlay."));
                }
            }, main);
        } catch (SecurityException e) {
            status.setText("Camera permission not granted.\n"
                    + "Grant it in Settings > Apps > ICF > Permissions.");
            StarService.log("camera overlay: no CAMERA permission");
        } catch (Exception e) {
            status.setText("Camera error: " + e.getMessage());
            StarService.log("camera overlay open failed: " + e);
        }
    }

    private void closeCamera() {
        try { if (session != null) session.close(); } catch (Exception ignored) {}
        session = null;
        try { if (camera != null) camera.close(); } catch (Exception ignored) {}
        camera = null;
    }

    private static class CameraManagerHolder {
        private final Context ctx;
        CameraManagerHolder(Context ctx) { this.ctx = ctx; }
        android.hardware.camera2.params.StreamConfigurationMap map(String id)
                throws Exception {
            CameraManager cm = (CameraManager) ctx.getSystemService(Context.CAMERA_SERVICE);
            return cm.getCameraCharacteristics(id).get(
                    CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
        }
    }

    public void hide() {
        main.removeCallbacks(hideControls);
        main.post(() -> {
            closeCamera();
            if (root != null && wm != null) {
                try { wm.removeView(root); } catch (Exception ignored) {}
            }
            root = null; texture = null; status = null;
            StarService.log("camera overlay hidden");
        });
    }
}

package dev.icarv27.starplus;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Outline;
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
import android.view.MotionEvent;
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
    private static final String KEY_X = "cam_x", KEY_Y = "cam_y";
    private static final String KEY_W = "cam_w", KEY_H = "cam_h";

    private final Context ctx;
    private final Handler main = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private FrameLayout root;
    private WindowManager.LayoutParams lp;
    private TextureView texture;
    private TextView status;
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

            TextView hint = new TextView(ctx);
            hint.setText("Drag to move • drag sides to resize");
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
            lp.gravity = Gravity.TOP | Gravity.START;
            lp.x = x; lp.y = y;
            installTouch();
            try {
                wm.addView(root, lp);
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

    private void installTouch() {
        root.setOnTouchListener(new View.OnTouchListener() {
            private float downX, downY;
            private int startX, startY, startW, startH, mode; // 0 move, 1 left,2 right,3 top,4 bottom,5 corner
            @Override public boolean onTouch(View v, MotionEvent e) {
                int edge = dp(28);
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getRawX(); downY = e.getRawY();
                        startX = lp.x; startY = lp.y; startW = lp.width; startH = lp.height;
                        float lx = e.getX(), ly = e.getY();
                        boolean l = lx < edge, r = lx > lp.width - edge;
                        boolean t = ly < edge, b = ly > lp.height - edge;
                        mode = (r && b) ? 5 : l ? 1 : r ? 2 : t ? 3 : b ? 4 : 0;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int dx = (int) (e.getRawX() - downX);
                        int dy = (int) (e.getRawY() - downY);
                        int minW = dp(220), minH = dp(150);
                        if (mode == 0) { lp.x = startX + dx; lp.y = startY + dy; }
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
                        try { wm.updateViewLayout(root, lp); } catch (Exception ignored) {}
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        prefs().edit().putInt(KEY_X, lp.x).putInt(KEY_Y, lp.y)
                                .putInt(KEY_W, lp.width).putInt(KEY_H, lp.height).apply();
                        StarService.log("camera overlay geometry " + lp.width + "x" + lp.height
                                + " at " + lp.x + "," + lp.y);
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
            String want = prefs().getString(KEY_CAMERA_ID, null);
            String id = ids[0];
            for (String c : ids) if (c.equals(want)) id = c;
            status.setText("Opening camera " + id + "...");
            final String chosen = id;
            cm.openCamera(id, new CameraDevice.StateCallback() {
                @Override public void onOpened(CameraDevice device) {
                    camera = device;
                    try {
                        st.setDefaultBufferSize(1280, 720);
                        final Surface surface = new Surface(st);
                        device.createCaptureSession(Collections.singletonList(surface),
                                new CameraCaptureSession.StateCallback() {
                                    @Override public void onConfigured(CameraCaptureSession s) {
                                        session = s;
                                        try {
                                            CaptureRequest.Builder b = device.createCaptureRequest(
                                                    CameraDevice.TEMPLATE_PREVIEW);
                                            b.addTarget(surface);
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

    public void hide() {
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

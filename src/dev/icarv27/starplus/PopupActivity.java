package dev.icarv27.starplus;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

/** Fallback popup that needs no overlay permission. */
public class PopupActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean finishing;
    private final Runnable finishRunnable = new Runnable() {
        @Override public void run() { finishAnimated(); }
    };

    private void finishAnimated() {
        if (finishing) return;
        finishing = true;
        View content = findViewById(android.R.id.content);
        View child = content instanceof android.view.ViewGroup
                && ((android.view.ViewGroup) content).getChildCount() > 0
                ? ((android.view.ViewGroup) content).getChildAt(0) : content;
        PopupDesign.animateOut(child, PopupDesign.isAnimatedDesign(this), this::finish);
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        String mode = getIntent().getStringExtra("mode");
        String msg = getIntent().getStringExtra("msg");
        if (getWindow() != null) {
            getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(
                    Color.TRANSPARENT));
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL);
        }
        setFinishOnTouchOutside(true);
        if ("fuel".equals(mode)) {
            buildFuelPrompt();
            handler.postDelayed(finishRunnable, 15000);
        } else {
            buildBanner(msg == null ? "" : msg);
            handler.postDelayed(finishRunnable, 2600);
        }
    }

    private void buildBanner(String msg) {
        setContentView(PopupDesign.banner(this, msg));
        if (getWindow() != null) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.width = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.TOP | Gravity.LEFT;
            lp.x = PopupDesign.dp(this, 10);
            lp.y = PopupDesign.dp(this, 10);
            getWindow().setAttributes(lp);
        }
    }

    private void buildFuelPrompt() {
        View box = PopupDesign.fuelPrompt(this,
                () -> {
                    if (StarService.instance != null) {
                        StarService.instance.openFuelFlap("prompt button");
                    }
                    finishAnimated();
                },
                this::finishAnimated);
        setContentView(box);
        if (getWindow() != null) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.width = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.CENTER;
            getWindow().setAttributes(lp);
        }
        final float[] down = new float[4];
        box.setOnTouchListener((v, e) -> {
            if (getWindow() == null) return false;
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                down[0] = e.getRawX(); down[1] = e.getRawY();
                down[2] = lp.x; down[3] = lp.y;
                return true;
            }
            if (e.getAction() == MotionEvent.ACTION_MOVE) {
                lp.x = (int) (down[2] + e.getRawX() - down[0]);
                lp.y = (int) (down[3] + e.getRawY() - down[1]);
                getWindow().setAttributes(lp);
                return true;
            }
            return false;
        });
    }

    @Override protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handler.removeCallbacks(finishRunnable);
        recreate();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(finishRunnable);
        super.onDestroy();
    }
}

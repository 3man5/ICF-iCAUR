package dev.icarv27.starplus;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Fallback popup that needs no overlay permission. */
public class PopupActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable finishRunnable = new Runnable() {
        @Override public void run() { finish(); }
    };

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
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
        TextView tv = new TextView(this);
        tv.setText(msg);
        tv.setTextSize(30);
        tv.setTextColor(Color.rgb(245, 245, 255));
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(28), dp(18), dp(28), dp(18));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(240, 37, 48, 74));
        bg.setCornerRadius(dp(26));
        tv.setBackground(bg);
        setContentView(tv);
        if (getWindow() != null) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.width = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            lp.y = dp(70);
            getWindow().setAttributes(lp);
        }
    }

    private void buildFuelPrompt() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(245, 11, 12, 14));
        bg.setCornerRadius(dp(36));
        bg.setStroke(dp(2), Color.rgb(247, 181, 0));
        box.setBackground(bg);
        box.setPadding(dp(20), dp(20), dp(20), dp(20));
        TextView icon = new TextView(this);
        icon.setText("\u26fd");
        icon.setTextSize(54);
        icon.setGravity(Gravity.CENTER);
        box.addView(icon);
        Button open = new Button(this);
        open.setText("Open fuel flap");
        open.setTextSize(26);
        open.setTextColor(Color.WHITE);
        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(Color.rgb(26, 117, 255));
        btnBg.setCornerRadius(dp(24));
        open.setBackground(btnBg);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(92));
        blp.topMargin = dp(14);
        open.setLayoutParams(blp);
        open.setOnClickListener(v -> {
            if (StarService.instance != null) {
                StarService.instance.openFuelFlap("prompt button");
            }
            finish();
        });
        box.addView(open);
        TextView hint = new TextView(this);
        hint.setText("Drag to move  \u2022  tap outside to close  \u2022  15s");
        hint.setTextSize(14);
        hint.setTextColor(Color.rgb(170, 180, 195));
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, dp(12), 0, 0);
        box.addView(hint);
        setContentView(box);
        if (getWindow() != null) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.width = dp(340);
            lp.height = dp(340);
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

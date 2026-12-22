package dev.icarv27.starplus;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

public class MainActivity extends Activity {
    public static MainActivity instance;
    private TextView statusView, logView, chipsView, shortValue, longValue, doubleValue, oemView, themeValue;
    private Switch serviceSwitch, autoParkSwitch, fuelPromptSwitch, blockSwitch, popupSwitch, logSwitch, explorerSwitch;
    private TextView panoShortValue, panoLongValue, panoDoubleValue, cameraValue;
    private LinearLayout logCard;
    private TextView regenValue, regenLowValue, languageValue, updateValue, designValue;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean pendingBlock, pendingPopup, suppressBlockListener;
    private String pendingDownloadUrl, pendingDownloadVersion;
    private static final int REQ_WRITE_STORAGE = 9909;

    static int BG, CARD, TEXT, DIM, ROW, ROW_SEL, DIALOG_BG, BORDER, WARN;
    static int AMBER; // OEM primary blue: #008CFF light / #1A75FF night
    static boolean darkTheme = true;
    static boolean teslaDesign = false; // design_mode: 0 iCAUR, 1 Tesla, 2 Liquid Glass
    static boolean liquidDesign = false;

    private void initPalette() {
        teslaDesign = prefs().getInt("design_mode", 0) == 1;
        liquidDesign = prefs().getInt("design_mode", 0) == 2;
        int mode = prefs().getInt("theme_mode", 0);
        boolean deviceDark = (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        darkTheme = mode == 1 || (mode == 0 && deviceDark);
        if (darkTheme) {
            // OEM night, darker: surface2 #0E0F11, item white10, text #F5F5FF
            BG = Color.rgb(11, 12, 14); CARD = Color.argb(26, 255, 255, 255);
            TEXT = Color.argb(242, 245, 245, 255); DIM = Color.argb(166, 245, 245, 255);
            ROW = Color.argb(23, 255, 255, 255); ROW_SEL = Color.argb(41, 255, 255, 255);
            DIALOG_BG = Color.rgb(22, 24, 29); BORDER = Color.argb(40, 255, 255, 255);
            WARN = Color.rgb(255, 150, 120); AMBER = Color.rgb(26, 117, 255);
        } else {
            // OEM light: dialog #E9EDF5, item white70, text #18191A
            BG = Color.rgb(233, 237, 245); CARD = Color.argb(179, 255, 255, 255);
            TEXT = Color.argb(242, 24, 25, 26); DIM = Color.argb(153, 24, 25, 26);
            ROW = Color.argb(179, 255, 255, 255); ROW_SEL = Color.WHITE;
            DIALOG_BG = Color.rgb(233, 237, 245); BORDER = Color.argb(26, 0, 0, 0);
            WARN = Color.rgb(200, 70, 40); AMBER = Color.rgb(0, 140, 255);
        }
        teslaPalette();
        liquidPalette();
    }

    private void teslaPalette() {
        if (!teslaDesign) return;
        // Tesla minimal: flat dark grey / white, one blue accent
        AMBER = Color.rgb(62, 106, 225);
        if (darkTheme) {
            BG = Color.rgb(23, 26, 32); CARD = Color.rgb(35, 38, 45);
            TEXT = Color.WHITE; DIM = Color.rgb(154, 154, 154);
            ROW = Color.rgb(35, 38, 45); ROW_SEL = Color.rgb(46, 50, 58);
            DIALOG_BG = Color.rgb(35, 38, 45); BORDER = Color.argb(31, 255, 255, 255);
        } else {
            BG = Color.rgb(244, 244, 244); CARD = Color.WHITE;
            TEXT = Color.rgb(23, 26, 32); DIM = Color.rgb(92, 94, 98);
            ROW = Color.WHITE; ROW_SEL = Color.rgb(238, 238, 238);
            DIALOG_BG = Color.WHITE; BORDER = Color.argb(20, 0, 0, 0);
        }
    }

    private void liquidPalette() {
        if (!liquidDesign) return;
        // True liquid glass over an animated water backdrop
        AMBER = Color.rgb(0, 170, 255);
        if (darkTheme) {
            BG = Color.rgb(8, 24, 44); CARD = Color.argb(40, 255, 255, 255);
            TEXT = Color.WHITE; DIM = Color.argb(205, 225, 242, 255);
            ROW = Color.argb(38, 255, 255, 255); ROW_SEL = Color.argb(72, 255, 255, 255);
            DIALOG_BG = Color.argb(120, 20, 44, 72); BORDER = Color.argb(130, 255, 255, 255);
        } else {
            BG = Color.rgb(196, 228, 248); CARD = Color.rgb(255, 255, 255);
            TEXT = Color.rgb(10, 34, 56); DIM = Color.argb(190, 20, 60, 92);
            ROW = Color.rgb(255, 255, 255); ROW_SEL = Color.argb(150, 255, 255, 255);
            DIALOG_BG = Color.rgb(235, 248, 255); BORDER = Color.argb(150, 255, 255, 255);
        }
    }

    private AlertDialog.Builder dialogBuilder() {
        return new AlertDialog.Builder(new android.view.ContextThemeWrapper(this,
                darkTheme ? android.R.style.Theme_Material_Dialog_Alert
                        : android.R.style.Theme_Material_Light_Dialog_Alert));
    }


    // OEM dialog: opaque card, centered title, Confirm (highlight) + Cancel (secondary)
    private AlertDialog showOemDialog(String title, View content,
                                      String confirmLabel, String cancelLabel,
                                      final Runnable onConfirm, final Runnable onCancel,
                                      boolean cancelable) {
        if (isFinishing() || isDestroyed()) return null;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        if (arabic()) root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackground(liquidDesign ? PopupDesign.glassCard(this, darkTheme, dp(14), true)
                : teslaDesign ? PopupDesign.teslaCard(this, darkTheme, dp(14), true)
                : rounded(DIALOG_BG, dp(13)));
        root.setPadding(dp(28), dp(24), dp(28), dp(24));
        TextView t = text(title, 21, TEXT, false);
        t.setGravity(Gravity.CENTER);
        root.addView(t);
        if (content != null) {
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.topMargin = dp(18);
            content.setLayoutParams(clp);
            root.addView(content);
        }
        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(22);
        buttons.setLayoutParams(blp);
        final AlertDialog[] holder = new AlertDialog[1];
        if (confirmLabel != null) {
            Button confirm = new Button(this);
            confirm.setText(confirmLabel);
            confirm.setTextSize(25);
            confirm.setTextColor(Color.WHITE);
            confirm.setBackground(primaryBg(dp(teslaDesign ? 10 : 11)));
            confirm.setMinimumHeight(dp(56));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(210), dp(62));
            confirm.setLayoutParams(lp);
            confirm.setOnClickListener(v -> {
                if (holder[0] != null) holder[0].dismiss();
                if (onConfirm != null) onConfirm.run();
            });
            buttons.addView(confirm);
        }
        if (cancelLabel != null) {
            View spacer = new View(this);
            spacer.setLayoutParams(new LinearLayout.LayoutParams(dp(18), 1));
            buttons.addView(spacer);
            Button cancel = new Button(this);
            cancel.setText(cancelLabel);
            cancel.setTextSize(25);
            cancel.setTextColor(TEXT);
            cancel.setBackground(secondaryBg(dp(teslaDesign ? 10 : 11)));
            cancel.setMinimumHeight(dp(56));
            cancel.setLayoutParams(new LinearLayout.LayoutParams(dp(210), dp(62)));
            cancel.setOnClickListener(v -> {
                if (holder[0] != null) holder[0].dismiss();
                if (onCancel != null) onCancel.run();
            });
            buttons.addView(cancel);
        }
        root.addView(buttons);
        AlertDialog dialog = dialogBuilder().setView(root).create();
        holder[0] = dialog;
        dialog.setCancelable(cancelable);
        dialog.setCanceledOnTouchOutside(cancelable);
        try {
            dialog.show();
        } catch (Exception e) {
            StarService.log("dialog show failed: " + e);
            return null;
        }
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setDimAmount(0.55f);
            dialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND
                    | android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            dialog.getWindow().setLayout(
                    (int) (getResources().getDisplayMetrics().widthPixels * 0.78),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return dialog;
    }

    private TextView messageView(String msg) {
        TextView t = text(msg, 17, DIM, false);
        t.setLineSpacing(0, 1.25f);
        return t;
    }


    private boolean arabic() { return prefs().getInt("language", 0) == 1; }
    private String t(String en, String ar) { return arabic() ? ar : en; }

    private int dp(int v) { return (int) (v * 1.38f * getResources().getDisplayMetrics().density); }
    private SharedPreferences prefs() { return getSharedPreferences(StarService.PREFS, Context.MODE_PRIVATE); }

    private android.graphics.drawable.StateListDrawable tileBg() {
        android.graphics.drawable.StateListDrawable d =
                new android.graphics.drawable.StateListDrawable();
        if (liquidDesign) {
            d.addState(new int[]{android.R.attr.state_pressed},
                    PopupDesign.glassCard(this, darkTheme, dp(12), true));
            d.addState(new int[]{android.R.attr.state_focused},
                    PopupDesign.glassCard(this, darkTheme, dp(12), true));
            d.addState(new int[]{},
                    PopupDesign.glassCard(this, darkTheme, dp(12), false));
        } else if (teslaDesign) {
            d.addState(new int[]{android.R.attr.state_pressed},
                    PopupDesign.teslaCard(this, darkTheme, dp(10), true));
            d.addState(new int[]{android.R.attr.state_focused},
                    PopupDesign.teslaCard(this, darkTheme, dp(10), true));
            d.addState(new int[]{},
                    PopupDesign.teslaCard(this, darkTheme, dp(10), false));
        } else {
            d.addState(new int[]{android.R.attr.state_pressed}, rounded(ROW_SEL, dp(11)));
            d.addState(new int[]{android.R.attr.state_focused}, rounded(ROW_SEL, dp(11)));
            d.addState(new int[]{}, rounded(ROW, dp(11)));
        }
        return d;
    }

    private GradientDrawable rounded(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }

    private android.graphics.drawable.Drawable primaryBg(float radius) {
        if (liquidDesign) return PopupDesign.glassPrimary(this, radius, false);
        return teslaDesign ? PopupDesign.teslaPrimary(this, darkTheme, radius, false)
                : rounded(AMBER, radius);
    }

    private android.graphics.drawable.Drawable secondaryBg(float radius) {
        if (liquidDesign) return PopupDesign.glassCard(this, darkTheme, radius, false);
        return teslaDesign ? PopupDesign.teslaCard(this, darkTheme, radius, false)
                : rounded(darkTheme ? Color.argb(26, 255, 255, 255)
                        : Color.argb(13, 0, 0, 0), radius);
    }

    /** Tesla flat backdrop / Liquid Glass animated water backdrop. */
    private android.graphics.drawable.Drawable appBackground() {
        if (!liquidDesign) return rounded(BG, dp(14));
        final GradientDrawable water = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                darkTheme ? new int[]{Color.rgb(6, 42, 78), Color.rgb(0, 110, 140),
                        Color.rgb(40, 60, 150)}
                        : new int[]{Color.rgb(168, 220, 250), Color.rgb(120, 210, 235),
                        Color.rgb(190, 200, 250)});
        water.setCornerRadius(dp(14));
        water.setStroke(Math.max(1, dp(1)), Color.argb(120, 255, 255, 255));
        // Slow water-like colour drift
        final int[][] stops = darkTheme
                ? new int[][]{{Color.rgb(6, 42, 78), Color.rgb(0, 110, 140), Color.rgb(40, 60, 150)},
                        {Color.rgb(10, 70, 110), Color.rgb(0, 150, 160), Color.rgb(70, 50, 160)}}
                : new int[][]{{Color.rgb(168, 220, 250), Color.rgb(120, 210, 235), Color.rgb(190, 200, 250)},
                        {Color.rgb(190, 235, 245), Color.rgb(150, 220, 210), Color.rgb(205, 190, 250)}};
        android.animation.ValueAnimator drift =
                android.animation.ValueAnimator.ofFloat(0f, 1f);
        drift.setDuration(6000);
        drift.setRepeatMode(android.animation.ValueAnimator.REVERSE);
        drift.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        drift.addUpdateListener(a -> {
            float f = (Float) a.getAnimatedValue();
            int[] colors = new int[3];
            for (int i = 0; i < 3; i++) {
                colors[i] = (Integer) new android.animation.ArgbEvaluator()
                        .evaluate(f, stops[0][i], stops[1][i]);
            }
            water.setColors(colors);
        });
        drift.start();
        return water;
    }

    private GradientDrawable orb(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        g.setGradientRadius(dp(420));
        g.setColors(new int[]{color, Color.TRANSPARENT});
        return g;
    }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size * 1.43f);
        t.setTextColor(color);
        if (teslaDesign) {
            t.setTypeface(Typeface.create("sans-serif-medium",
                    bold ? Typeface.BOLD : Typeface.NORMAL));
            t.setLetterSpacing(-0.01f);
        } else if (bold) {
            t.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return t;
    }

    private LinearLayout card(String title) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        if (teslaDesign) {
            c.setPadding(0, dp(6), 0, 0);
        } else {
            c.setPadding(0, dp(6), 0, 0);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(16);
        c.setLayoutParams(lp);
        TextView h = text(title,
                teslaDesign ? 16 : 17, DIM, teslaDesign);
        if (teslaDesign) {
            h.setPadding(dp(4), 0, 0, dp(2));
        }
        c.addView(h);
        return c;
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        instance = this;
        initPalette();
        // Show as a floating popup card instead of a full page
        setFinishOnTouchOutside(true);
        if (getWindow() != null) {
            getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(
                    Color.TRANSPARENT));
            getWindow().setDimAmount(0.55f);
            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND
                    | android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        boolean landscape = getResources().getDisplayMetrics().widthPixels
                > getResources().getDisplayMetrics().heightPixels;
        // No-scroll dashboard: landscape = 3 columns, portrait = segmented tabs
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(16), dp(24), dp(12));
        if (arabic()) root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        View contentView = root;

        // Slim header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView badge = text("ICF", 18, Color.rgb(247, 181, 0), true);
        if (teslaDesign) badge.setTextColor(AMBER);
        header.addView(badge);
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(dp(14), 0, 0, 0);
        titles.addView(text("iCAUR Custom Feature", 23, TEXT, true));
        titles.addView(text("v" + currentVersion() + " Beta", 14, DIM, false));
        header.addView(titles);
        View hSpacer = new View(this);
        hSpacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        header.addView(hSpacer);
        TextView aboutMe = text("\u2615 " + t("About me", "عني"), 16, AMBER, true);
        aboutMe.setContentDescription(t("About me and support", "عني والدعم"));
        aboutMe.setFocusable(true);
        aboutMe.setPadding(dp(16), dp(10), dp(16), dp(10));
        aboutMe.setBackground(secondaryBg(dp(teslaDesign ? 10 : 11)));
        aboutMe.setOnClickListener(v -> showAbout());
        header.addView(aboutMe);
        View aboutGap = new View(this);
        aboutGap.setLayoutParams(new LinearLayout.LayoutParams(dp(10), 1));
        header.addView(aboutGap);
        TextView gear = text("⚙", 26, DIM, true);
        gear.setContentDescription(t("Settings", "الإعدادات"));
        gear.setFocusable(true);
        gear.setPadding(dp(16), dp(6), dp(16), dp(6));
        gear.setBackground(secondaryBg(dp(teslaDesign ? 10 : 11)));
        header.addView(gear);
        View gearGap = new View(this);
        gearGap.setLayoutParams(new LinearLayout.LayoutParams(dp(10), 1));
        header.addView(gearGap);
        TextView close = text("✕", 24, DIM, true);
        close.setContentDescription("Close ICF");
        close.setFocusable(true);
        close.setPadding(dp(14), dp(6), dp(14), dp(6));
        close.setBackground(secondaryBg(dp(teslaDesign ? 10 : 11)));
        close.setOnClickListener(v -> finish());
        header.addView(close);
        root.addView(header);

        // Status strip (compact, one card)
        statusView = text("service off", 16, TEXT, false);
        statusView.setBackground(tileBg());
        statusView.setPadding(dp(14), dp(8), dp(14), dp(8));
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stlp.topMargin = dp(8);
        statusView.setLayoutParams(stlp);
        root.addView(statusView);
        chipsView = text("", 13, DIM, false);
        chipsView.setPadding(dp(4), dp(4), 0, 0);
        chipsView.setMaxLines(1);
        chipsView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        chipsView.setVisibility(View.GONE);
        root.addView(chipsView);
        oemView = text("", 13, DIM, false);
        oemView.setPadding(dp(4), dp(2), 0, 0);
        oemView.setMaxLines(2);
        oemView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        oemView.setVisibility(View.GONE);
        root.addView(oemView);

        // Main: Star | Automation. Everything else lives in Settings (gear).
        LinearLayout col1 = new LinearLayout(this);
        LinearLayout col2 = new LinearLayout(this);
        LinearLayout settingsPage = new LinearLayout(this);
        for (LinearLayout col : new LinearLayout[]{col1, col2, settingsPage}) {
            col.setOrientation(LinearLayout.VERTICAL);
            if (arabic()) col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        }
        final LinearLayout mainBody = new LinearLayout(this);
        if (landscape) {
            mainBody.setOrientation(LinearLayout.HORIZONTAL);
            if (arabic()) mainBody.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            col1.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            col2.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            col2.setPadding(dp(24), 0, 0, 0);
            mainBody.addView(col1); mainBody.addView(col2);
        } else {
            mainBody.setOrientation(LinearLayout.VERTICAL);
            mainBody.addView(col1); mainBody.addView(col2);
        }
        mainBody.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(mainBody);
        final ScrollView settingsScroll = new ScrollView(this);
        settingsScroll.setVisibility(View.GONE);
        settingsScroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        settingsScroll.addView(settingsPage);
        root.addView(settingsScroll);
        gear.setOnClickListener(v -> {
            boolean showSettings = settingsScroll.getVisibility() != View.VISIBLE;
            settingsScroll.setVisibility(showSettings ? View.VISIBLE : View.GONE);
            mainBody.setVisibility(showSettings ? View.GONE : View.VISIBLE);
            gear.setTextColor(showSettings ? AMBER : DIM);
        });

        // Star button card + Test (col1)
        LinearLayout starCard = card(t("Steering wheel custom key", "زر عجلة القيادة المخصص"));
        shortValue = actionRow(starCard, t("Short press", "ضغطة قصيرة"), StarService.KEY_ACTION);
        longValue = actionRow(starCard, t("Long press  (hold 0.8s)", "ضغطة طويلة (0.8 ثانية)"), StarService.KEY_ACTION_LONG);
        doubleValue = actionRow(starCard, t("Double press  (2 quick clicks)", "ضغطة مزدوجة"), StarService.KEY_ACTION_DOUBLE);
        col1.addView(starCard);
        LinearLayout testCard = card(t("Test", "اختبار"));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(8), 0, 0);
        row.addView(testButton(t("Short", "قصيرة"), StarService.KEY_ACTION));
        View spacer = new View(this);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(dp(10), 1));
        row.addView(spacer);
        row.addView(testButton(t("Long", "طويلة"), StarService.KEY_ACTION_LONG));
        View spacer2 = new View(this);
        spacer2.setLayoutParams(new LinearLayout.LayoutParams(dp(10), 1));
        row.addView(spacer2);
        row.addView(testButton(t("Double", "مزدوجة"), StarService.KEY_ACTION_DOUBLE));
        testCard.addView(row);
        settingsPage.addView(testCard);

        // Automation switches (col2)
        LinearLayout autoCard = card(t("Automation", "الأتمتة"));
        serviceSwitch = switchRow(autoCard, t("Service enabled", "الخدمة مفعلة"),
                t("Listen in background, start on boot", "تعمل في الخلفية وتبدأ مع التشغيل"));
        autoParkSwitch = switchRow(autoCard, t("Auto open fuel flap on Park", "فتح غطاء الوقود تلقائياً عند الوقوف"),
                t("Opens every time you shift into P", "يفتح عند التبديل إلى P"));
        fuelPromptSwitch = switchRow(autoCard, t("Fuel flap prompt on Park", "زر فتح غطاء البترول عند الوقوف"),
                t("Big movable button for 15 seconds instead of auto open", "زر كبير قابل للتحريك لمدة 15 ثانية"));
        blockSwitch = switchRow(autoCard, t("Block OEM star function", "حظر وظيفة النجمة الأصلية"),
                t("ICF only — OEM action will not fire", "ICF فقط — لن تعمل الوظيفة الأصلية"));
        popupSwitch = switchRow(autoCard, t("Show popup on action", "إظهار نافذة عند التنفيذ"),
                t("On-screen confirmation like OEM", "تأكيد على الشاشة مثل الأصلي"));
        col2.addView(autoCard);

        LinearLayout panoCard = card(t("Panoramic button (540)", "زر البانوراما (540)"));
        panoShortValue = actionRow(panoCard, t("Short press", "ضغطة قصيرة"),
                StarService.KEY_PANO_ACTION);
        panoLongValue = actionRow(panoCard, t("Long press  (hold 0.8s)", "ضغطة طويلة (0.8 ثانية)"),
                StarService.KEY_PANO_LONG);
        panoDoubleValue = actionRow(panoCard, t("Double press  (2 quick clicks)", "ضغطة مزدوجة"),
                StarService.KEY_PANO_DOUBLE);
        col1.addView(panoCard);
        LinearLayout cameraCard = card(t("Camera overlay", "نافذة الكاميرا"));
        cameraValue = actionRow(cameraCard, t("Select camera", "اختيار الكاميرا"),
                "camera_select");
        actionRow(cameraCard, t("Open camera overlay", "فتح نافذة الكاميرا"),
                "camera_open").setText(t("Open", "فتح"));
        settingsPage.addView(cameraCard);

        // Energy + Settings (col3)
        LinearLayout energyCard = card(t("Energy recovery", "استعادة الطاقة"));
        regenLowValue = actionRow(energyCard, t("Low level", "المستوى المنخفض"), "regen_low");
        regenValue = actionRow(energyCard, t("Custom level", "المستوى المخصص"), "regen_custom");
        settingsPage.addView(energyCard);
        LinearLayout settingsCard = card(t("Settings", "الإعدادات"));
        themeValue = actionRow(settingsCard, t("Appearance", "المظهر"), "theme_mode");
        designValue = actionRow(settingsCard, t("Design", "التصميم"), "design_mode");
        languageValue = actionRow(settingsCard, t("Language", "اللغة"), "language");
        updateValue = actionRow(settingsCard, t("Check for updates", "التحقق من التحديثات"), "update");
        updateValue.setText("v0.9.20 Beta");
        explorerSwitch = switchRow(settingsCard, t("Button Explorer", "مستكشف الأزرار"),
                t("Log other vehicle buttons", "تسجيل أزرار السيارة الأخرى"));
        logSwitch = switchRow(settingsCard, t("Show log", "إظهار السجل"),
                t("Diagnostic log", "سجل التشخيص"));
        settingsPage.addView(settingsCard);

        // Log card (hidden by default, capped height)
        logCard = card(t("Log", "السجل"));
        logCard.setVisibility(prefs().getBoolean(StarService.KEY_SHOW_LOG, false)
                ? View.VISIBLE : View.GONE);
        logView = text("", 13, DIM, false);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setTextIsSelectable(true);
        logView.setMaxLines(6);
        logView.setPadding(0, dp(6), 0, 0);
        logCard.addView(logView);
        LinearLayout logBtns = new LinearLayout(this);
        logBtns.setOrientation(LinearLayout.HORIZONTAL);
        Button share = new Button(this);
        share.setText(t("Share log", "مشاركة السجل"));
        share.setTextSize(20);
        share.setTextColor(Color.WHITE);
        share.setBackground(primaryBg(dp(teslaDesign ? 10 : 11)));
        share.setPadding(dp(16), dp(8), dp(16), dp(8));
        share.setOnClickListener(v -> shareLog());
        logBtns.addView(share);
        Button clear = new Button(this);
        clear.setText(t("Clear log", "مسح السجل"));
        clear.setTextSize(20);
        clear.setTextColor(TEXT);
        clear.setBackground(tileBg());
        clear.setPadding(dp(16), dp(8), dp(16), dp(8));
        LinearLayout.LayoutParams clp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp2.leftMargin = dp(10);
        clear.setLayoutParams(clp2);
        clear.setOnClickListener(v -> {
            synchronized (StarService.LOG) { StarService.LOG.clear(); }
            refreshLog();
        });
        logBtns.addView(clear);
        logCard.addView(logBtns);
        settingsPage.addView(logCard);

        // Bottom action bar — low-frequency actions, always visible
        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams bblp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bblp.topMargin = dp(8);
        bottomBar.setLayoutParams(bblp);
        String[][] bottomActions = {
                {t("About", "حول"), "about"},
                {t("Disclaimer", "إخلاء المسؤولية"), "disclaimer"},
                {t("Export", "تصدير"), "export"},
                {t("Reset", "تعيين"), "reset"}};
        for (String[] ba : bottomActions) {
            Button b = new Button(this);
            b.setText(ba[0]);
            b.setTextSize(19);
            b.setAllCaps(false);
            b.setTextColor(TEXT);
            b.setBackground(tileBg());
            b.setPadding(dp(14), dp(8), dp(14), dp(8));
            LinearLayout.LayoutParams blp3 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp3.rightMargin = dp(8);
            b.setLayoutParams(blp3);
            final String key = ba[1];
            b.setOnClickListener(v -> {
                if ("about".equals(key)) showAbout();
                else if ("disclaimer".equals(key)) showDisclaimer();
                else if ("export".equals(key)) exportSettings();
                else confirmReset();
            });
            bottomBar.addView(b);
        }
        View bSpacer = new View(this);
        bSpacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        bottomBar.addView(bSpacer);
        TextView owner = text("ICF  •  Owner: GHD  •  v0.9.20 Beta", 13, DIM, false);
        owner.setOnClickListener(v -> showAbout());
        bottomBar.addView(owner);
        settingsPage.addView(bottomBar);

        android.widget.FrameLayout frame = new android.widget.FrameLayout(this);
        frame.setBackground((teslaDesign || liquidDesign) ? appBackground() : rounded(BG, dp(13)));
        frame.setClipToOutline(true);
        frame.addView(contentView);
        setContentView(frame);
        if (getWindow() != null) {
            android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
            boolean land = dm.widthPixels > dm.heightPixels;
            getWindow().setLayout((int) (dm.widthPixels * (land ? 0.82 : 0.86)),
                    (int) (dm.heightPixels * 0.84));
            getWindow().setGravity(Gravity.CENTER);
        }
        bindSwitches();
        refreshAll();
        if (!prefs().getBoolean("disclaimer_accepted", false)) {
            showDisclaimer();
        } else {
            handler.postDelayed(this::checkRuntimePermissions, 600);
        }
    }

    @Override protected void onPause() {
        handler.removeCallbacks(tick);
        super.onPause();
    }

    private TextView actionRow(LinearLayout parent, String label, final String prefKey) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(16), 0, dp(16));
        row.setBackground(tileBg());
        if (teslaDesign) row.setElevation(dp(6));
        row.setFocusable(true);
        row.setMinimumHeight(dp(54));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        row.setLayoutParams(lp);
        TextView l = text("   " + label, 19, TEXT, true);
        l.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(l);
        final TextView value = text("", 16, DIM, false);
        value.setSingleLine(true);
        value.setEllipsize(android.text.TextUtils.TruncateAt.END);
        value.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.34));
        row.addView(value);
        TextView chev = text("   ›   ", 22, DIM, false);
        row.addView(chev);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
                if ("theme_mode".equals(prefKey)) showThemePicker();
                else if ("design_mode".equals(prefKey)) showDesignPicker();
                else if ("about".equals(prefKey)) showAbout();
                else if ("disclaimer".equals(prefKey)) showDisclaimer();
                else if ("language".equals(prefKey)) showLanguagePicker();
                else if ("export".equals(prefKey)) exportSettings();
                else if ("reset".equals(prefKey)) confirmReset();
                else if ("update".equals(prefKey)) checkForUpdates();
                else if ("regen_custom".equals(prefKey)) showRegenPicker(false);
                else if ("regen_low".equals(prefKey)) showRegenPicker(true);
                else if ("camera_select".equals(prefKey)) showCameraPicker();
                else if ("camera_open".equals(prefKey)) openCameraOverlayTest();
                else showPicker(labelText(prefKey), prefKey, value);
            }
        });
        parent.addView(row);
        return value;
    }



    // OEM item_custom_wheel: tile, name left, radio right
    private LinearLayout radioRow(String label, boolean selected,
                                  final TextView[] nameOut, final TextView[] radioOut, int idx) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(16), dp(20), dp(16));
        row.setMinimumHeight(dp(60));
        row.setBackground(tileBg());
        if (teslaDesign) row.setElevation(dp(6));
        row.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        row.setLayoutParams(lp);
        TextView name = text(label, 19, selected ? TEXT : DIM, teslaDesign && selected);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(name);
        TextView radio = text(teslaDesign ? (selected ? "\u2713" : "") : (selected ? "\u25cf" : "\u25cb"), 22, selected ? AMBER : DIM, true);
        row.addView(radio);
        nameOut[idx] = name;
        radioOut[idx] = radio;
        return row;
    }

    private void updateRadioRows(TextView[] names, TextView[] radios, int selected) {
        for (int j = 0; j < names.length; j++) {
            names[j].setTextColor(j == selected ? TEXT : DIM);
            radios[j].setText(teslaDesign ? (j == selected ? "\u2713" : "") : (j == selected ? "\u25cf" : "\u25cb"));
            radios[j].setTextColor(j == selected ? AMBER : DIM);
        }
    }

    private void showThemePicker() {
        final String[] names = {"Auto (device settings)", "Dark", "Light"};
        final int current = prefs().getInt("theme_mode", 0);
        final int[] selected = {current};
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(10), dp(10), dp(10), dp(10));
        final TextView[] nameViews = new TextView[names.length];
        final TextView[] radioViews = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            LinearLayout r = radioRow(names[i], i == current, nameViews, radioViews, i);
            r.setOnClickListener(v -> {
                selected[0] = idx;
                updateRadioRows(nameViews, radioViews, idx);
            });
            list.addView(r);
        }
        showOemDialog("Appearance", list, "Confirm", "Cancel",
                () -> {
                    prefs().edit().putInt("theme_mode", selected[0]).apply();
                    recreate();
                }, null, true);
    }

    private void showDesignPicker() {
        final String[] names = {t("iCAUR", "iCAUR"),
                t("Tesla", "تسلا"),
                t("Liquid Glass", "الزجاج السائل")};
        final int current = prefs().getInt("design_mode", 0);
        final int[] selected = {current};
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(10), dp(10), dp(10), dp(10));
        final TextView[] nameViews = new TextView[names.length];
        final TextView[] radioViews = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            LinearLayout r = radioRow(names[i], i == current, nameViews, radioViews, i);
            r.setOnClickListener(v -> {
                selected[0] = idx;
                updateRadioRows(nameViews, radioViews, idx);
            });
            list.addView(r);
        }
        showOemDialog(t("Design", "التصميم"), list,
                t("Confirm", "تأكيد"), t("Cancel", "إلغاء"),
                () -> {
                    prefs().edit().putInt("design_mode", selected[0]).apply();
                    StarService.log("design = " + names[selected[0]]);
                    recreate();
                }, null, true);
    }

    private void showRegenPicker(final boolean lowLevel) {
        final int min = lowLevel ? 0 : 20;
        final int[] value = {prefs().getInt(lowLevel
                ? StarService.KEY_REGEN_LOW : StarService.KEY_REGEN_CUSTOM,
                lowLevel ? 20 : 100)};
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        final TextView big = text(String.valueOf(value[0]), 34, TEXT, true);
        big.setGravity(Gravity.CENTER);
        box.addView(big);
        TextView hint = text(lowLevel
                ? "Low energy recovery intensity (OEM Low = 20)"
                : "Custom energy recovery intensity", 15, DIM, false);
        hint.setGravity(Gravity.CENTER);
        box.addView(hint);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(18), 0, 0);
        final android.widget.SeekBar seek = new android.widget.SeekBar(this);
        seek.setMax(100 - min);
        seek.setProgress(value[0] - min);
        seek.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        seek.setScaleY(1.6f);
        try {
            seek.getProgressDrawable().setTint(AMBER);
            seek.getThumb().setTint(AMBER);
        } catch (Exception ignored) {}
        Button minus = new Button(this);
        minus.setText("-");
        minus.setTextSize(28);
        minus.setTextColor(TEXT);
        minus.setBackground(secondaryBg(dp(teslaDesign ? 10 : 11)));
        minus.setLayoutParams(new LinearLayout.LayoutParams(dp(64), dp(56)));
        Button plus = new Button(this);
        plus.setText("+");
        plus.setTextSize(28);
        plus.setTextColor(TEXT);
        plus.setBackground(secondaryBg(dp(teslaDesign ? 10 : 11)));
        plus.setLayoutParams(new LinearLayout.LayoutParams(dp(64), dp(56)));
        row.addView(minus);
        row.addView(seek);
        row.addView(plus);
        box.addView(row);
        LinearLayout marks = new LinearLayout(this);
        marks.setOrientation(LinearLayout.HORIZONTAL);
        TextView m20 = text(min + (lowLevel ? "  Min" : "  Low"), 14, DIM, false);
        m20.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView m100 = text("100  Max", 14, DIM, false);
        marks.addView(m20);
        marks.addView(m100);
        box.addView(marks);
        seek.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar sb, int progress, boolean fromUser) {
                value[0] = progress + min;
                big.setText(String.valueOf(value[0]));
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar sb) {}
            @Override public void onStopTrackingTouch(android.widget.SeekBar sb) {}
        });
        minus.setOnClickListener(v -> seek.setProgress(Math.max(0, seek.getProgress() - 5)));
        plus.setOnClickListener(v -> seek.setProgress(Math.min(100 - min, seek.getProgress() + 5)));
        showOemDialog(lowLevel ? "Energy recovery low level" : "Energy recovery custom level",
                box, "Confirm", "Cancel",
                () -> {
                    prefs().edit().putInt(lowLevel
                            ? StarService.KEY_REGEN_LOW : StarService.KEY_REGEN_CUSTOM,
                            value[0]).apply();
                    StarService.log("energy recovery " + (lowLevel ? "low" : "custom")
                            + " level = " + value[0]);
                    refreshAll();
                }, null, true);
    }

    private void showDisclaimer() {
        boolean accepted = prefs().getBoolean("disclaimer_accepted", false);
        showOemDialog("Disclaimer",
                messageView("Use ICF under your own responsibility.\n\n"
                        + "This is an unofficial modification and is not affiliated with "
                        + "iCAUR or Chery. It changes vehicle functions through the car's "
                        + "internal systems.\n\n"
                        + "The owner (GHD) is not responsible for any damage, malfunction, "
                        + "accident, or warranty issues resulting from its use.\n\n"
                        + "Test all functions only while parked. By tapping Agree, you "
                        + "accept full responsibility for using this app."),
                accepted ? "Close" : "Agree", accepted ? null : "Exit",
                () -> {
                    prefs().edit().putBoolean("disclaimer_accepted", true).apply();
                    handler.postDelayed(this::checkRuntimePermissions, 600);
                },
                accepted ? null : () -> finish(), accepted);
    }

    private void showLanguagePicker() {
        String[] names = {"English", "العربية"};
        int current = prefs().getInt("language", 0);
        final int[] selected = {current};
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        TextView[] nameViews = new TextView[names.length];
        TextView[] radioViews = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            LinearLayout r = radioRow(names[i], i == current, nameViews, radioViews, i);
            r.setOnClickListener(v -> {
                selected[0] = idx;
                updateRadioRows(nameViews, radioViews, idx);
            });
            list.addView(r);
        }
        showOemDialog(t("Language", "اللغة"), list,
                t("Confirm", "تأكيد"), t("Cancel", "إلغاء"),
                () -> {
                    prefs().edit().putInt("language", selected[0]).apply();
                    recreate();
                }, null, true);
    }

    private void exportSettings() {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n  \"app\": \"ICF\",\n  \"owner\": \"GHD\",\n");
        java.util.Map<String, ?> all = prefs().getAll();
        boolean first = true;
        for (java.util.Map.Entry<String, ?> e : all.entrySet()) {
            if (!first) sb.append(",\n");
            first = false;
            sb.append("  \"").append(e.getKey()).append("\": ");
            Object v = e.getValue();
            if (v instanceof String) sb.append("\"").append(v).append("\"");
            else sb.append(String.valueOf(v));
        }
        sb.append("\n}");
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_SUBJECT, "ICF settings");
        i.putExtra(Intent.EXTRA_TEXT, sb.toString());
        try { startActivity(Intent.createChooser(i, t("Export settings", "تصدير الإعدادات"))); }
        catch (Exception ex) { StarService.log("export failed: " + ex); }
    }

    private void confirmReset() {
        showOemDialog(t("Reset settings?", "إعادة تعيين الإعدادات؟"),
                messageView(t("All ICF settings will return to defaults. "
                        + "The OEM star code will be restored and the service stopped.",
                        "ستعود جميع إعدادات ICF إلى الوضع الافتراضي.")),
                t("Reset", "تعيين"), t("Cancel", "إلغاء"),
                () -> {
                    if (StarService.oemCode(this) == StarService.OEM_BLOCK_CODE) {
                        StarService.restoreOem(this);
                    }
                    stopService(new Intent(this, StarService.class));
                    prefs().edit().clear()
                            .putBoolean("disclaimer_accepted", true).apply();
                    StarService.log("settings reset");
                    recreate();
                }, null, true);
    }

    private String currentVersion() {
        try {
            String v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return v.replaceAll("[^0-9.]", "");
        } catch (Exception e) {
            return "0.9.20";
        }
    }

    private void checkForUpdates() {
        if (updateValue != null) updateValue.setText(t("Checking...", "جارٍ التحقق..."));
        final String current = currentVersion();
        new Thread(() -> {
            String latest = null;
            String url = null;
            String error = null;
            try {
                // All releases (not only /latest): handles pre-releases and
                // non-numeric tags such as Beta_Release by also reading the
                // version from the release name, e.g. "Version 0.4.9-beta".
                java.net.HttpURLConnection c = (java.net.HttpURLConnection)
                        new java.net.URL("https://api.github.com/repos/3man5/ICF-iCAUR/releases?per_page=20")
                                .openConnection();
                c.setConnectTimeout(10000);
                c.setReadTimeout(10000);
                c.setRequestProperty("Accept", "application/vnd.github+json");
                c.setRequestProperty("User-Agent", "ICF-Android");
                int code = c.getResponseCode();
                java.io.InputStream in = code >= 200 && code < 300
                        ? c.getInputStream() : c.getErrorStream();
                StringBuilder sb = new StringBuilder();
                if (in != null) {
                    java.io.BufferedReader r = new java.io.BufferedReader(
                            new java.io.InputStreamReader(in, "UTF-8"));
                    String line;
                    while ((line = r.readLine()) != null) sb.append(line);
                    r.close();
                }
                if (code < 200 || code >= 300) {
                    error = "GitHub HTTP " + code;
                } else {
                    // Split per release and take the highest version found
                    String[] chunks = sb.toString().split("\"tag_name\"\\s*:\\s*\"");
                    java.util.regex.Pattern ver = java.util.regex.Pattern
                            .compile("([0-9]+\\.[0-9]+(?:\\.[0-9]+)?)");
                    java.util.regex.Pattern apk = java.util.regex.Pattern
                            .compile("\"browser_download_url\"\\s*:\\s*\"([^\"]+\\.apk)\"");
                    for (int i = 1; i < chunks.length; i++) {
                        String chunk = chunks[i];
                        String head = chunk.substring(0, Math.min(chunk.length(), 600));
                        java.util.regex.Matcher vm = ver.matcher(head);
                        if (!vm.find()) continue;
                        String foundVer = vm.group(1);
                        // Only a release that actually carries an .apk asset
                        // counts, and its own asset URL stays paired with it.
                        java.util.regex.Matcher um = apk.matcher(chunk);
                        if (!um.find()) continue;
                        if (latest == null || compareVersions(foundVer, latest) > 0) {
                            latest = foundVer;
                            url = um.group(1);
                        }
                    }
                    if (latest == null) error = "no release version found";
                }
            } catch (Exception e) {
                error = String.valueOf(e);
            }
            if (error != null) StarService.log("update check failed: " + error);
            else StarService.log("update check: current v" + current + ", latest v" + latest);
            final String found = latest;
            final String downloadUrl = url;
            final String err = error;
            handler.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (updateValue != null) updateValue.setText("v" + current + " Beta");
                if (found == null) {
                    showOemDialog(t("Check for updates", "التحقق من التحديثات"),
                            messageView(t("Could not check for updates. "
                                    + "Check the internet connection and try again."
                                    + (err != null ? "\n\n" + err : ""),
                                    "تعذر التحقق من التحديثات.")),
                            t("Close", "إغلاق"), null, null, null, true);
                } else if (compareVersions(found, current) > 0) {
                    showOemDialog(t("Update available", "يتوفر تحديث"),
                            messageView(t("ICF v" + found + " is available.\n\n"
                                    + "Download and install it over the current version; "
                                    + "your settings are kept.",
                                    "يتوفر إصدار جديد v" + found)),
                            t("Download", "تنزيل"), t("Later", "لاحقاً"),
                            () -> {
                                if (!installGranted()) {
                                    prefs().edit().putBoolean("install_perm_asked", false).apply();
                                    checkInstallPermission();
                                    return;
                                }
                                downloadUpdate(downloadUrl, found);
                            }, null, true);
                } else {
                    showOemDialog(t("Check for updates", "التحقق من التحديثات"),
                            messageView(t("You are on the latest version (v" + current + " Beta).",
                                    "أنت على أحدث إصدار (v" + current + " Beta).")),
                            t("Close", "إغلاق"), null, null, null, true);
                }
            });
        }).start();
    }

    /** In-app update: progress popup download, then launch the installer. */
    private void downloadUpdate(final String downloadUrl, final String version) {
        // Public Downloads destination needs WRITE_EXTERNAL_STORAGE on
        // Android 9 and older (targetSdk 28); ask first, resume on grant.
        if (Build.VERSION.SDK_INT >= 23 && Build.VERSION.SDK_INT <= 28
                && checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            pendingDownloadUrl = downloadUrl;
            pendingDownloadVersion = version;
            requestPermissions(new String[]{
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE},
                    REQ_WRITE_STORAGE);
            return;
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        final TextView status = text(t("Downloading ICF v" + version + "...",
                "جارٍ تنزيل ICF v" + version + "..."), 17, TEXT, false);
        status.setGravity(Gravity.CENTER);
        box.addView(status);
        final android.widget.ProgressBar bar = new android.widget.ProgressBar(
                this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(0);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(18));
        blp.topMargin = dp(18);
        bar.setLayoutParams(blp);
        box.addView(bar);
        final TextView pct = text("0%", 16, DIM, true);
        pct.setGravity(Gravity.CENTER);
        pct.setPadding(0, dp(10), 0, 0);
        box.addView(pct);

        final android.app.DownloadManager dm = (android.app.DownloadManager)
                getSystemService(Context.DOWNLOAD_SERVICE);
        final long[] downloadId = {-1};
        final boolean[] cancelled = {false};
        final AlertDialog dialog = showOemDialog(
                t("Downloading update", "تنزيل التحديث"), box, null,
                t("Cancel", "إلغاء"), null,
                () -> {
                    cancelled[0] = true;
                    if (dm != null && downloadId[0] >= 0) dm.remove(downloadId[0]);
                    StarService.log("update download cancelled");
                }, false);
        if (dm == null) {
            if (dialog != null) dialog.dismiss();
            showOemDialog(t("Check for updates", "التحقق من التحديثات"),
                    messageView(t("Download service is not available on this device.",
                            "خدمة التنزيل غير متاحة.")),
                    t("Close", "إغلاق"), null, null, null, true);
            return;
        }
        try {
            android.app.DownloadManager.Request req =
                    new android.app.DownloadManager.Request(Uri.parse(downloadUrl));
            req.setTitle("ICF v" + version);
            req.setDescription(t("Downloading update", "تنزيل التحديث"));
            req.setMimeType("application/vnd.android.package-archive");
            req.setNotificationVisibility(
                    android.app.DownloadManager.Request.VISIBILITY_VISIBLE);
            req.setDestinationInExternalPublicDir(
                    android.os.Environment.DIRECTORY_DOWNLOADS,
                    "ICF-v" + version + ".apk");
            downloadId[0] = dm.enqueue(req);
            StarService.log("update download started: " + downloadUrl);
        } catch (Exception e) {
            if (dialog != null) dialog.dismiss();
            StarService.log("update download failed to start: " + e);
            showOemDialog(t("Check for updates", "التحقق من التحديثات"),
                    messageView(t("Could not start the download.\n\n" + e,
                            "تعذر بدء التنزيل.")),
                    t("Close", "إغلاق"), null, null, null, true);
            return;
        }
        final Runnable[] poll = new Runnable[1];
        poll[0] = () -> {
            if (cancelled[0] || isFinishing() || isDestroyed()) return;
            android.database.Cursor cur = null;
            try {
                cur = dm.query(new android.app.DownloadManager.Query()
                        .setFilterById(downloadId[0]));
                if (cur != null && cur.moveToFirst()) {
                    int state = cur.getInt(cur.getColumnIndexOrThrow(
                            android.app.DownloadManager.COLUMN_STATUS));
                    long done = cur.getLong(cur.getColumnIndexOrThrow(
                            android.app.DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                    long total = cur.getLong(cur.getColumnIndexOrThrow(
                            android.app.DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                    if (total > 0) {
                        int percent = (int) (done * 100 / total);
                        bar.setProgress(percent);
                        pct.setText(percent + "%  •  " + (done / 1024) + " / "
                                + (total / 1024) + " KB");
                    }
                    if (state == android.app.DownloadManager.STATUS_SUCCESSFUL) {
                        bar.setProgress(100);
                        pct.setText("100%");
                        status.setText(t("Download complete. Opening installer...",
                                "اكتمل التنزيل. جارٍ فتح المثبت..."));
                        Uri uri = dm.getUriForDownloadedFile(downloadId[0]);
                        StarService.log("update downloaded: " + uri);
                        // Validate the APK and detect downgrade before installing:
                        // Android blocks older-over-newer with "package appears
                        // to be invalid", so guide the uninstall-first flow.
                        String localPath = null;
                        try {
                            android.database.Cursor c2 = dm.query(
                                    new android.app.DownloadManager.Query()
                                            .setFilterById(downloadId[0]));
                            if (c2 != null && c2.moveToFirst()) {
                                localPath = c2.getString(c2.getColumnIndexOrThrow(
                                        android.app.DownloadManager.COLUMN_LOCAL_FILENAME));
                            }
                            if (c2 != null) c2.close();
                        } catch (Exception ignored) {}
                        int apkCode = -1;
                        if (localPath != null) {
                            try {
                                android.content.pm.PackageInfo pi = getPackageManager()
                                        .getPackageArchiveInfo(localPath, 0);
                                if (pi != null) apkCode = pi.versionCode;
                            } catch (Exception ignored) {}
                        }
                        int myCode = 0;
                        try {
                            myCode = getPackageManager()
                                    .getPackageInfo(getPackageName(), 0).versionCode;
                        } catch (Exception ignored) {}
                        if (apkCode < 0) {
                            // Archive info unreadable (e.g. no local filename):
                            // do not hard-block; let the installer judge the
                            // file via the DownloadManager URI below.
                            StarService.log("update APK archive info unreadable, "
                                    + "launching installer anyway");
                        }
                        if (apkCode >= 0 && apkCode < myCode) {
                            if (dialog != null) dialog.dismiss();
                            showOemDialog(t("Downgrade to v" + version,
                                            "الرجوع إلى v" + version),
                                    messageView(t("Download complete. Android blocks "
                                            + "installing an older version over a newer "
                                            + "one (\"package appears to be invalid\").\n\n"
                                            + "1. Tap Uninstall below and remove ICF.\n"
                                            + "2. Open Downloads and install ICF-v"
                                            + version + ".apk.\n\n"
                                            + "Settings will be reset after uninstall.",
                                            "اكتمل التنزيل. يمنع أندرويد تثبيت إصدار "
                                            + "أقدم فوق أحدث. احذف ICF أولاً ثم ثبت "
                                            + "الملف من التنزيلات.")),
                                    t("Uninstall ICF", "حذف ICF"), t("Later", "لاحقاً"),
                                    () -> {
                                        try {
                                            startActivity(new Intent(Intent.ACTION_DELETE,
                                                    Uri.parse("package:" + getPackageName())));
                                        } catch (Exception e) {
                                            StarService.log("uninstall launch failed: " + e);
                                        }
                                    }, null, true);
                            return;
                        }
                        handler.postDelayed(() -> {
                            if (isFinishing() || isDestroyed()) return;
                            if (dialog != null) if (dialog != null) dialog.dismiss();
                            try {
                                Intent install = new Intent(Intent.ACTION_VIEW);
                                install.setDataAndType(uri,
                                        "application/vnd.android.package-archive");
                                install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                                        | Intent.FLAG_ACTIVITY_NEW_TASK);
                                startActivity(install);
                            } catch (Exception e) {
                                StarService.log("install launch failed: " + e);
                                showOemDialog(t("Check for updates", "التحقق من التحديثات"),
                                        messageView(t("Downloaded, but the installer "
                                                + "could not open.\n\n" + e,
                                                "تم التنزيل لكن تعذر فتح المثبت.")),
                                        t("Close", "إغلاق"), null, null, null, true);
                            }
                        }, 600);
                        return;
                    }
                    if (state == android.app.DownloadManager.STATUS_FAILED) {
                        int reason = cur.getInt(cur.getColumnIndexOrThrow(
                                android.app.DownloadManager.COLUMN_REASON));
                        if (dialog != null) dialog.dismiss();
                        StarService.log("update download failed, reason " + reason);
                        showOemDialog(t("Check for updates", "التحقق من التحديثات"),
                                messageView(t("Download failed (code " + reason
                                        + "). Check the internet connection and try again.",
                                        "فشل التنزيل.")),
                                t("Close", "إغلاق"), null, null, null, true);
                        return;
                    }
                }
            } catch (Exception e) {
                StarService.log("update download poll: " + e);
            } finally {
                if (cur != null) cur.close();
            }
            handler.postDelayed(poll[0], 300);
        };
        handler.postDelayed(poll[0], 300);
    }

    @Override public void onRequestPermissionsResult(int requestCode,
            String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 77) {
            int act = pendingCameraAction;
            pendingCameraAction = 0;
            if (grantResults.length > 0 && grantResults[0]
                    == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                if (act == 1) showCameraPicker();
                else if (act == 2) openCameraOverlayTest();
            }
            return;
        }
        if (requestCode != REQ_WRITE_STORAGE) return;
        String url = pendingDownloadUrl;
        String version = pendingDownloadVersion;
        pendingDownloadUrl = null;
        pendingDownloadVersion = null;
        if (grantResults.length > 0
                && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            if (url != null && version != null) downloadUpdate(url, version);
        } else if (!isFinishing() && !isDestroyed()) {
            showOemDialog(t("Check for updates", "التحقق من التحديثات"),
                    messageView(t("Storage permission is needed to save the "
                            + "update in Downloads. Allow it and tap Download "
                            + "again, or download ICF.apk manually.",
                            "يلزم إذن التخزين لحفظ التحديث في التنزيلات. "
                            + "اسمح به واضغط تنزيل مرة ثانية، أو نزّل "
                            + "ICF.apk يدوياً.")),
                    t("Close", "إغلاق"), null, null, null, true);
        }
    }

    private int compareVersions(String a, String b) {
        String[] pa = a.split("\\.");
        String[] pb = b.split("\\.");
        for (int i = 0; i < Math.max(pa.length, pb.length); i++) {
            int va = i < pa.length ? parseIntSafe(pa[i]) : 0;
            int vb = i < pb.length ? parseIntSafe(pb[i]) : 0;
            if (va != vb) return va - vb;
        }
        return 0;
    }

    private int parseIntSafe(String s) {
        try { return Integer.parseInt(s.replaceAll("[^0-9]", "")); }
        catch (Exception e) { return 0; }
    }

    private boolean overlayGranted() {
        return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this);
    }

    private boolean installGranted() {
        return Build.VERSION.SDK_INT < 26
                || getPackageManager().canRequestPackageInstalls();
    }

    private void checkRuntimePermissions() {
        if (!prefs().getBoolean("disclaimer_accepted", false)) return;
        if (!overlayGranted()) {
            showOemDialog(t("Popup permission needed", "يلزم إذن النوافذ المنبثقة"),
                    messageView(t("ICF needs permission to show popups over other apps, "
                            + "so fuel flap prompt and state messages can appear on the car screen.\n\n"
                            + "Tap Grant, then allow ICF in the list.",
                            "يحتاج ICF إذن إظهار النوافذ فوق التطبيقات الأخرى عشان تطلع رسايل الحالة وزر غطاء البترول.\n\nاضغط منح وفعّل ICF.")),
                    t("Grant", "منح"), t("Later", "بعدين"),
                    () -> {
                        if (!safeStart(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:" + getPackageName())), "popup")) {
                            pendingPopup = true;
                        }
                    },
                    () -> checkInstallPermission(), true);
        } else {
            checkInstallPermission();
        }
    }

    private void checkInstallPermission() {
        if (installGranted()) return;
        if (prefs().getBoolean("install_perm_asked", false)) return;
        prefs().edit().putBoolean("install_perm_asked", true).apply();
        showOemDialog(t("Update install permission", "إذن تثبيت التحديثات"),
                messageView(t("Allow ICF to install updates, so new versions from "
                        + "Check for updates can be installed directly.\n\n"
                        + "Tap Grant, then allow ICF in the list.",
                        "اسمح لـ ICF بتثبيت التحديثات عشان تقدر تركّب الإصدارات الجديدة مباشرة.\n\nاضغط منح وفعّل ICF.")),
                t("Grant", "منح"), t("Later", "بعدين"),
                () -> {
                    try {
                        startActivity(new Intent(
                                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:" + getPackageName())));
                    } catch (Exception e) {
                        StarService.log("install permission page failed: " + e);
                        safeStart(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES), "install");
                    }
                }, null, true);
    }

    // QR code for https://ko-fi.com/ghdom (PNG, base64)
    private static final String KOFI_QR_PNG_B64 = "iVBORw0KGgoAAAANSUhEUgAAAVwAAAFcAQAAAACsbTuBAAABP0lEQVR42u2bQY7DMAwDhf1A/v9L/cBtGi8j2Tl0jwuOkUPq6BQMKNJKY3y/MiimmGKKr+LQOsb7mpuf+/po5E/8YVH834snBteaPBxzRzezBjYs2ZBonDt5Xvsj2DBnQz9PPA7YgI2iG4vfgA38xm0qQqKxPeLV+bHRc0q7yCnebDxn21/pKJu8OsuekvGgHt2NwIZtT2nRVZKSRV5gwzOnKI9IOqZWhGILbPiycQWTqhhlBzZMvWj29pFbN0E3jP3G7B0ZS2eRU8Vv+HrR5dQrt9MPdMM7wy4jtkoLbDizoRPyXTHIsL5etKzbe4w+loUNW7/RJaJ+21McKa/OsqeMWyIUY8kpsLF899VirCIMugEb+2h+wAZslIGsUi3nG/iN/t1XG68woyenKKfkcqzBHJbzDf7JRTHFFH9T/AIBJEiagZaMtAAAAABJRU5ErkJggg==";

    private void showAbout() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView star = text("\u2605", 30, AMBER, true);
        star.setGravity(Gravity.CENTER);
        box.addView(star);
        TextView name = text("ICF — iCAUR Custom Feature", 20, TEXT, true);
        name.setGravity(Gravity.CENTER);
        box.addView(name);
        TextView msg = text("Made as a courtesy for the iCAUR Community,\n"
                + "from Oman to the World.\n\n"
                + "Owner: GHD\nContact: icaur@ss.om", 16, DIM, false);
        msg.setGravity(Gravity.CENTER);
        msg.setPadding(0, dp(14), 0, 0);
        box.addView(msg);
        TextView kofi = text("\u2615 Support on Ko-fi: ko-fi.com/ghdom", 16, AMBER, true);
        kofi.setGravity(Gravity.CENTER);
        kofi.setPadding(dp(14), dp(14), dp(14), dp(6));
        kofi.setFocusable(true);
        kofi.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://ko-fi.com/ghdom")));
            } catch (Exception e) {
                StarService.log("about: no browser for Ko-fi: " + e);
            }
        });
        box.addView(kofi);
        TextView kofiNote = text(t("ICF is free — a coffee is appreciated, never expected.",
                "ICF مجاني — القهوة مقدّرة وليست مطلوبة أبداً."), 14, DIM, false);
        kofiNote.setGravity(Gravity.CENTER);
        box.addView(kofiNote);
        try {
            byte[] qrBytes = android.util.Base64.decode(KOFI_QR_PNG_B64,
                    android.util.Base64.DEFAULT);
            android.graphics.Bitmap qrBmp = android.graphics.BitmapFactory
                    .decodeByteArray(qrBytes, 0, qrBytes.length);
            android.widget.ImageView qrView = new android.widget.ImageView(this);
            qrView.setImageBitmap(qrBmp);
            qrView.setBackgroundColor(Color.WHITE);
            qrView.setPadding(dp(8), dp(8), dp(8), dp(8));
            qrView.setContentDescription("Ko-fi QR code: ko-fi.com/ghdom");
            LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(dp(190), dp(190));
            qlp.topMargin = dp(14);
            qlp.gravity = Gravity.CENTER_HORIZONTAL;
            qrView.setLayoutParams(qlp);
            qrView.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW,
                            Uri.parse("https://ko-fi.com/ghdom")));
                } catch (Exception e) {
                    StarService.log("about: no browser for Ko-fi: " + e);
                }
            });
            box.addView(qrView);
            TextView scan = text(t("Scan with your phone to support",
                    "امسح بهاتفك للدعم"), 14, DIM, false);
            scan.setGravity(Gravity.CENTER);
            scan.setPadding(0, dp(8), 0, 0);
            box.addView(scan);
        } catch (Exception e) {
            StarService.log("about: QR failed: " + e);
        }
        showOemDialog("About", box, "Contact", "Close",
                () -> {
                    try {
                        Intent i = new Intent(Intent.ACTION_SENDTO,
                                Uri.parse("mailto:icaur@ss.om"));
                        i.putExtra(Intent.EXTRA_SUBJECT, "ICF — iCAUR Custom Feature");
                        startActivity(i);
                    } catch (Exception e) {
                        StarService.log("about: no email app: " + e);
                    }
                }, null, true);
    }

    private String labelText(String prefKey) {
        if (StarService.KEY_ACTION_LONG.equals(prefKey)) return "Long press";
        if (StarService.KEY_ACTION_DOUBLE.equals(prefKey)) return "Double press";
        if (StarService.KEY_PANO_ACTION.equals(prefKey)) return "Panoramic short press";
        if (StarService.KEY_PANO_LONG.equals(prefKey)) return "Panoramic long press";
        if (StarService.KEY_PANO_DOUBLE.equals(prefKey)) return "Panoramic double press";
        return "Short press";
    }

    private int pendingCameraAction; // 1 picker, 2 open overlay

    private void showCameraPicker() {
        if (checkSelfPermission(android.Manifest.permission.CAMERA)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            pendingCameraAction = 1;
            requestPermissions(new String[]{android.Manifest.permission.CAMERA}, 77);
            return;
        }
        String[] ids;
        try {
            android.hardware.camera2.CameraManager cm = (android.hardware.camera2.CameraManager)
                    getSystemService(Context.CAMERA_SERVICE);
            ids = cm.getCameraIdList();
        } catch (Exception e) {
            ids = new String[0];
            StarService.log("camera list failed: " + e);
        }
        StarService.log("cameras available: " + java.util.Arrays.toString(ids));
        if (ids.length == 0) {
            showOemDialog(t("Select camera", "اختيار الكاميرا"),
                    messageView(t("No camera is exposed to apps on this car. "
                            + "The panoramic cameras may not be available via Camera2.",
                            "لا توجد كاميرا متاحة للتطبيقات في هذه السيارة.")),
                    t("Close", "إغلاق"), null, null, null, true);
            return;
        }
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(10), dp(10), dp(10), dp(10));
        String current = prefs().getString(CameraOverlay.KEY_CAMERA_ID,
                    CameraOverlay.DEFAULT_CAMERA_ID);
        final int[] selected = {0};
        final TextView[] nameViews = new TextView[ids.length];
        final TextView[] radioViews = new TextView[ids.length];
        for (int i = 0; i < ids.length; i++) {
            if (ids[i].equals(current)) selected[0] = i;
            String facing = "";
            try {
                android.hardware.camera2.CameraManager cm =
                        (android.hardware.camera2.CameraManager)
                                getSystemService(Context.CAMERA_SERVICE);
                Integer f = cm.getCameraCharacteristics(ids[i]).get(
                        android.hardware.camera2.CameraCharacteristics.LENS_FACING);
                if (f != null) facing = f == 0 ? " (front)" : f == 1 ? " (back)" : " (external)";
            } catch (Exception ignored) {}
            final int idx = i;
            LinearLayout r = radioRow("\ud83d\udcf7  Camera " + ids[i] + facing,
                    ids[i].equals(current), nameViews, radioViews, i);
            final String[] finalIdsTap = ids;
            r.setOnClickListener(v -> {
                selected[0] = idx;
                updateRadioRows(nameViews, radioViews, idx);
                // Save immediately on tap so selection can never be lost.
                boolean ok = prefs().edit().putString(CameraOverlay.KEY_CAMERA_ID,
                        finalIdsTap[idx]).commit();
                StarService.log("camera overlay selected camera "
                        + finalIdsTap[idx] + " saved=" + ok);
                refreshAll();
            });
            list.addView(r);
        }
        ScrollView sv = new ScrollView(this);
        sv.addView(list);
        final String[] finalIds = ids;
        showOemDialog(t("Select camera", "اختيار الكاميرا"), sv,
                t("Confirm", "تأكيد"), t("Cancel", "إلغاء"),
                () -> {
                    prefs().edit().putString(CameraOverlay.KEY_CAMERA_ID,
                            finalIds[selected[0]]).commit();
                    StarService.log("camera overlay selected camera "
                            + finalIds[selected[0]]);
                    refreshAll();
                }, null, true);
    }

    private void openCameraOverlayTest() {
        if (checkSelfPermission(android.Manifest.permission.CAMERA)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            pendingCameraAction = 2;
            requestPermissions(new String[]{android.Manifest.permission.CAMERA}, 77);
            return;
        }
        if (StarService.instance == null) {
            prefs().edit().putBoolean(StarService.KEY_ENABLED, true).apply();
            startService(new Intent(this, StarService.class));
            handler.postDelayed(() -> {
                if (StarService.instance != null) StarService.instance.showCameraOverlay();
            }, 800);
        } else {
            StarService.instance.showCameraOverlay();
        }
    }

    private void showPicker(String title, final String prefKey, final TextView valueView) {
        final int current = prefs().getInt(prefKey, 0);
        final int[] selected = {current};
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(10), dp(10), dp(10), dp(10));
        final TextView[] nameViews = new TextView[StarService.ACTION_NAMES.length];
        final TextView[] radioViews = new TextView[StarService.ACTION_NAMES.length];
        for (int i = 0; i < StarService.ACTION_NAMES.length; i++) {
            final int idx = i;
            String group = i == 0 ? "" : (i <= 2 || i == 10 ? "ICF  \u2022  " : "OEM  \u2022  ");
            String[] icons = {"\u2014  ", "\u26fd  ", "\ud83d\udca1  ", "\ud83c\udd7f  ",
                    "\u2668  ", "\u2668  ", "\u2744  ", "\ud83d\udd12  ", "\u2744  ", "\u267b  ",
                    "\ud83d\udcf7  "};
            String[] arNames = {"لا شيء", "فتح غطاء الوقود", "تبديل المصابيح إيقاف/عودة",
                    "الركن التلقائي (APA)", "تدفئة عجلة القيادة", "تدفئة مقعد السائق",
                    "تهوية مقعد السائق", "قفل نوافذ الركاب", "إزالة ضباب الزجاج",
                    "استعادة الطاقة منخفض/مخصص", "فتح/إغلاق نافذة الكاميرا"};
            String label = icons[i] + group + (arabic() ? arNames[i] : StarService.ACTION_NAMES[i])
                    + (i == 9 ? " (" + prefs().getInt(StarService.KEY_REGEN_LOW, 20)
                            + " / " + prefs().getInt(StarService.KEY_REGEN_CUSTOM, 100) + ")" : "");
            LinearLayout r = radioRow(label,
                    i == current, nameViews, radioViews, i);
            r.setOnClickListener(v -> {
                selected[0] = idx;
                updateRadioRows(nameViews, radioViews, idx);
            });
            list.addView(r);
        }
        ScrollView sv = new ScrollView(this);
        sv.addView(list);
        sv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (getResources().getDisplayMetrics().heightPixels * 0.52)));
        showOemDialog(title, sv, "Confirm", "Cancel",
                () -> {
                    prefs().edit().putInt(prefKey, selected[0]).apply();
                    StarService.log(prefKey + " = " + StarService.ACTION_NAMES[selected[0]]);
                    refreshAll();
                }, null, true);
    }

    private Switch switchRow(LinearLayout parent, String label, String sub) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(12), dp(16), dp(12));
        row.setBackground(tileBg());
        if (teslaDesign) row.setElevation(dp(6));
        row.setMinimumHeight(dp(60));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(6);
        row.setLayoutParams(rlp);
        Switch sw = new Switch(this);
        sw.setScaleX(1.28f);
        sw.setScaleY(1.28f);
        sw.setTextOn("ON");
        sw.setTextOff("OFF");
        sw.setShowText(true);
        sw.setSwitchTextAppearance(this, android.R.style.TextAppearance_Small);
        // ON = OEM primary blue, OFF = muted grey-red, disabled = faded
        sw.setTrackTintList(new ColorStateList(
                new int[][]{
                        {android.R.attr.state_checked, android.R.attr.state_enabled},
                        {-android.R.attr.state_enabled},
                        {}},
                new int[]{liquidDesign ? Color.rgb(34, 197, 94) : teslaDesign ? (darkTheme ? Color.rgb(46, 50, 58) : Color.rgb(216, 216, 216)) : AMBER,
                        darkTheme ? Color.argb(90, 160, 90, 90) : Color.argb(90, 200, 120, 120),
                        liquidDesign ? Color.rgb(229, 57, 53)
                                : darkTheme ? Color.rgb(105, 72, 72) : Color.rgb(222, 190, 190)}));
        sw.setThumbTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{(teslaDesign && !liquidDesign) ? AMBER : Color.WHITE,
                        darkTheme ? Color.rgb(200, 200, 205) : Color.WHITE}));
        sw.setTag(row);
        row.addView(sw);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(18), 0, 0, 0);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        texts.addView(text(label, 18, TEXT, false));
        texts.addView(text(sub, 13, DIM, false));
        row.addView(texts);
        parent.addView(row);
        return sw;
    }

    private Button testButton(String label, final String prefKey) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(20);
        b.setTextColor(TEXT);
        b.setBackground(tileBg());
        b.setMinimumHeight(dp(44));
        b.setPadding(dp(12), dp(10), dp(12), dp(10));
        b.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (StarService.instance == null) {
                    StarService.log("test: service off");
                    android.widget.Toast.makeText(MainActivity.this,
                            "Turn on Service enabled first", android.widget.Toast.LENGTH_LONG).show();
                    return;
                }
                int action = prefs().getInt(prefKey, 0);
                if (action == 3) {
                    showOemDialog(t("Start Auto Parking?", "بدء الركن التلقائي؟"),
                            messageView(t("APA test will toggle Auto Parking. "
                                    + "Make sure the area around the car is clear.",
                                    "سيبدل الاختبار الركن التلقائي. تأكد أن حول السيارة خالٍ.")),
                            t("Confirm", "تأكيد"), t("Cancel", "إلغاء"),
                            () -> {
                                if (StarService.instance != null) {
                                    StarService.instance.fireAction(3, "test");
                                }
                            }, null, true);
                } else {
                    StarService.instance.fireAction(action, "test");
                }
            }
        });
        return b;
    }

    private void bindSwitches() {
        serviceSwitch.setChecked(prefs().getBoolean(StarService.KEY_ENABLED, false));
        autoParkSwitch.setChecked(prefs().getBoolean(StarService.KEY_AUTO_PARK, false));
        if (fuelPromptSwitch != null) fuelPromptSwitch.setChecked(
                prefs().getBoolean(StarService.KEY_FUEL_PROMPT, false));
        blockSwitch.setChecked(prefs().getInt(StarService.KEY_BLOCK_MODE, 0) != 0);
        popupSwitch.setChecked(prefs().getBoolean(StarService.KEY_POPUP, true));
        logSwitch.setChecked(prefs().getBoolean(StarService.KEY_SHOW_LOG, false));
        if (explorerSwitch != null) {
            explorerSwitch.setChecked(
                    prefs().getBoolean(StarService.KEY_BUTTON_EXPLORER, true));
            explorerSwitch.setOnCheckedChangeListener((v, checked) -> {
                prefs().edit().putBoolean(StarService.KEY_BUTTON_EXPLORER, checked).apply();
                StarService.log("button explorer = " + checked);
                refreshAll();
            });
        }
        logSwitch.setOnCheckedChangeListener((v, checked) -> {
            prefs().edit().putBoolean(StarService.KEY_SHOW_LOG, checked).apply();
            if (logCard != null) logCard.setVisibility(checked ? View.VISIBLE : View.GONE);
            refreshAll();
        });

        serviceSwitch.setOnCheckedChangeListener((v, checked) -> {
            prefs().edit().putBoolean(StarService.KEY_ENABLED, checked).apply();
            if (checked) startService(new Intent(this, StarService.class));
            else stopService(new Intent(this, StarService.class));
            refreshAll();
        });
        autoParkSwitch.setOnCheckedChangeListener((v, checked) -> {
            prefs().edit().putBoolean(StarService.KEY_AUTO_PARK, checked)
                    .putBoolean(StarService.KEY_FUEL_PROMPT, checked ? false
                            : prefs().getBoolean(StarService.KEY_FUEL_PROMPT, false)).apply();
            if (checked && fuelPromptSwitch != null) fuelPromptSwitch.setChecked(false);
            StarService.log("auto fuel on Park = " + checked);
            refreshAll();
        });
        if (fuelPromptSwitch != null) fuelPromptSwitch.setOnCheckedChangeListener((v, checked) -> {
            prefs().edit().putBoolean(StarService.KEY_FUEL_PROMPT, checked)
                    .putBoolean(StarService.KEY_AUTO_PARK, checked ? false
                            : prefs().getBoolean(StarService.KEY_AUTO_PARK, false)).apply();
            if (checked) {
                autoParkSwitch.setChecked(false);
                if (StarService.instance != null) StarService.instance.showFuelPrompt();
            }
            StarService.log("fuel prompt on Park = " + checked);
            refreshAll();
        });
        blockSwitch.setOnCheckedChangeListener((v, checked) -> {
            if (suppressBlockListener) return;
            if (checked) {
                if (prefs().getInt(StarService.KEY_BLOCK_MODE, 0) == 0) showBlockPicker();
            } else {
                prefs().edit().putInt(StarService.KEY_BLOCK_MODE, 0)
                        .putBoolean(StarService.KEY_BLOCK_OEM, false).apply();
                if (StarService.oemCode(this) == StarService.OEM_BLOCK_CODE) {
                    StarService.restoreOem(this);
                }
                StarService.log("block OEM off");
                refreshAll();
            }
        });
        popupSwitch.setOnCheckedChangeListener((v, checked) -> {
            prefs().edit().putBoolean(StarService.KEY_POPUP, checked).apply();
            if (checked && Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
                pendingPopup = true;
                StarService.log("popup: grant 'display over other apps' then come back");
                if (!safeStart(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())), "popup")) pendingPopup = false;
            }
            refreshAll();
        });
        if (prefs().getBoolean(StarService.KEY_ENABLED, false)) {
            startService(new Intent(this, StarService.class));
        }
    }

    private boolean safeStart(Intent i, String what) {
        // Ask the system for the grant: try the specific permission page,
        // then the general list, then the app details page.
        Intent[] attempts = new Intent[] {
                i,
                new Intent(i.getAction()),
                new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())),
                new Intent(Settings.ACTION_SETTINGS)
        };
        for (Intent attempt : attempts) {
            try {
                startActivity(attempt);
                StarService.log(what + ": opened system grant page " + attempt.getAction());
                return true;
            } catch (Exception e) {
                StarService.log(what + ": system page " + attempt.getAction()
                        + " not available (" + e + ")");
            }
        }
        showOemDialog(t("Permission", "الإذن"),
                messageView(t("The system permission page could not be opened on this car. "
                        + "Open Settings > Apps > ICF and allow the permission there.",
                        "ما قدرنا نفتح صفحة إذن النظام. افتح الإعدادات > التطبيقات > ICF وفعّل الإذن من هناك.")),
                t("Open Settings", "افتح الإعدادات"), t("Later", "بعدين"),
                () -> {
                    try { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
                    catch (Exception ignored) {}
                }, null, true);
        return false;
    }

    private void showBlockPicker() {
        String[] options = {
                "Counteract OEM action (recommended)",
                "Code 99 block (experimental)"};
        final int[] selected = {0};
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        TextView[] nameViews = new TextView[options.length];
        TextView[] radioViews = new TextView[options.length];
        for (int i = 0; i < options.length; i++) {
            final int idx = i;
            LinearLayout r = radioRow(options[i], i == 0, nameViews, radioViews, i);
            r.setOnClickListener(v -> {
                selected[0] = idx;
                updateRadioRows(nameViews, radioViews, idx);
            });
            list.addView(r);
        }
        showOemDialog("Block OEM star function", list, "Confirm", "Cancel",
                () -> {
                    if (selected[0] == 0) {
                        prefs().edit().putInt(StarService.KEY_BLOCK_MODE, 1)
                                .putBoolean(StarService.KEY_BLOCK_OEM, false).apply();
                        if (StarService.oemCode(this) == StarService.OEM_BLOCK_CODE) {
                            StarService.restoreOem(this);
                        }
                        StarService.log("block mode = counteract");
                        refreshAll();
                    } else {
                        if (!StarService.canWriteSettings(this)) {
                            pendingBlock = true;
                            boolean opened = safeStart(new Intent(
                                    Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                    Uri.parse("package:" + getPackageName())), "block OEM");
                            if (!opened) { pendingBlock = false; setBlockSwitch(false); }
                            return;
                        }
                        confirmBlock();
                    }
                },
                () -> { setBlockSwitch(false); refreshAll(); }, true);
    }

    private void setBlockSwitch(boolean checked) {
        suppressBlockListener = true;
        if (blockSwitch != null) blockSwitch.setChecked(checked);
        suppressBlockListener = false;
    }

    private void confirmBlock() {
        showOemDialog("Block OEM star function?",
                messageView("ICF sets the OEM star code to an unknown value (99), so the car "
                        + "should do nothing and only ICF acts.\n\n"
                        + "Warning: while blocked, opening Car Body in the OEM Settings app "
                        + "may crash that page. Turn this off here before using OEM Settings.\n\n"
                        + "To restore, turn Block OEM off here in ICF."),
                "Block OEM", "Cancel",
                () -> {
                    prefs().edit().putInt(StarService.KEY_BLOCK_MODE, 2)
                            .putBoolean(StarService.KEY_BLOCK_OEM, true).apply();
                    boolean ok = StarService.applyBlockOem(this);
                    StarService.log("block OEM enabled, applied=" + ok);
                    if (!ok) setBlockSwitch(false);
                    refreshAll();
                },
                () -> { setBlockSwitch(false); refreshAll(); }, true);
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c);
        if (prefs().getInt("theme_mode", 0) == 0) recreate();
    }

    @Override protected void onResume() {
        super.onResume();
        instance = this;
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 1000);
        if (pendingBlock && StarService.canWriteSettings(this)) {
            pendingBlock = false;
            confirmBlock();
        } else if (pendingBlock) {
            pendingBlock = false;
            setBlockSwitch(false);
        }
        if (pendingPopup) {
            pendingPopup = false;
            StarService.log("popup overlay permission = "
                    + (Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)));
        }
        refreshAll();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(tick);
        if (instance == this) instance = null;
        super.onDestroy();
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            refreshStatus();
            handler.postDelayed(this, 1500);
        }
    };

    public void refreshLog() {
        handler.post(new Runnable() {
            @Override public void run() {
                if (logView == null) return;
                StringBuilder sb = new StringBuilder();
                synchronized (StarService.LOG) {
                    int from = Math.max(0, StarService.LOG.size() - 40);
                    for (int i = from; i < StarService.LOG.size(); i++) {
                        sb.append(StarService.LOG.get(i)).append('\n');
                    }
                }
                logView.setText(sb.toString());
            }
        });
    }

    private String val(Integer v) { return v == null ? "-" : String.valueOf(v); }

    private void refreshStatus() {
        if (statusView == null) return;
        boolean on = StarService.instance != null;
        String statusText = on ? "●  " + StarService.instance.stateText()
                : "●  Service off — turn on Service enabled";
        android.text.SpannableString span = new android.text.SpannableString(statusText);
        span.setSpan(new android.text.style.ForegroundColorSpan(
                        on ? Color.rgb(38, 191, 89) : Color.rgb(255, 92, 77)),
                0, 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        statusView.setText(span);
        int code = StarService.oemCode(this);
        int mode = prefs().getInt(StarService.KEY_BLOCK_MODE, 0);
        oemView.setText(code == StarService.OEM_BLOCK_CODE
                ? "OEM star code = 99 (BLOCKED — ICF only). Turn off Block OEM before opening OEM Settings Car Body page."
                : "OEM star code = " + code + (mode == 1
                        ? "  •  Block: counteract (OEM action undone automatically)"
                        : "  •  Block: off (OEM action also fires)"));
        oemView.setTextColor(code == StarService.OEM_BLOCK_CODE ? AMBER : DIM);
        if (chipsView != null) {
            StarService svc = StarService.instance;
            chipsView.setText(svc == null ? "" :
                    t("Wheel heat ", "تدفئة المقود ") + val(svc.cachedValue(Bridge.FN_STEER_HEAT))
                    + "   •   " + t("Seat heat ", "تدفئة المقعد ") + val(svc.cachedValue(Bridge.FN_DRIVER_SEAT_HEAT))
                    + "   •   " + t("Seat vent ", "تهوية المقعد ") + val(svc.cachedValue(Bridge.FN_DRIVER_SEAT_VENT))
                    + "\n" + t("Defrost ", "إزالة الضباب ") + val(svc.cachedValue(Bridge.FN_FRONT_WIND_HEAT))
                    + "   •   " + t("Window lock ", "قفل النوافذ ") + val(svc.cachedValue(Bridge.FN_DISABLE_PASSENGER_WND))
                    + "   •   " + t("Regen ", "الاستعادة ") + val(svc.cachedValue(Bridge.FN_VCU_RGN_LEV_FB)));
        }
        boolean overlay = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this);
        oemView.append("\nPermissions: popup overlay " + (overlay ? "granted" : "not granted")
                + "  •  modify settings "
                + (StarService.canWriteSettings(this) ? "granted" : "not granted")
                + "\nPermissions: install updates "
                + (installGranted() ? "granted" : "not granted"));
    }

    private void updateSwitchRow(Switch sw) {
        if (sw == null || !(sw.getTag() instanceof View)) return;
        View row = (View) sw.getTag();
        if (sw.isChecked()) {
            if (teslaDesign) {
                GradientDrawable bg = new GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        new int[]{Color.argb(70, 62, 106, 225), Color.argb(70, 62, 106, 225)});
                bg.setCornerRadius(dp(10));
                bg.setStroke(dp(1), AMBER);
                row.setBackground(bg);
            } else {
                GradientDrawable bg = rounded(darkTheme
                        ? Color.argb(46, 26, 117, 255) : Color.argb(36, 0, 140, 255), dp(11));
                bg.setStroke(dp(1), AMBER);
                row.setBackground(bg);
            }
        } else {
            row.setBackground(tileBg());
        }
        sw.setContentDescription(sw.isChecked() ? "On" : "Off");
    }

    private void refreshAll() {
        updateSwitchRow(serviceSwitch);
        updateSwitchRow(autoParkSwitch);
        updateSwitchRow(fuelPromptSwitch);
        updateSwitchRow(blockSwitch);
        updateSwitchRow(popupSwitch);
        updateSwitchRow(logSwitch);
        if (shortValue != null) shortValue.setText(
                StarService.ACTION_NAMES[prefs().getInt(StarService.KEY_ACTION, 0)]);
        if (longValue != null) longValue.setText(
                StarService.ACTION_NAMES[prefs().getInt(StarService.KEY_ACTION_LONG, 0)]);
        if (doubleValue != null) doubleValue.setText(
                StarService.ACTION_NAMES[prefs().getInt(StarService.KEY_ACTION_DOUBLE, 0)]);
        if (panoShortValue != null) panoShortValue.setText(
                StarService.ACTION_NAMES[prefs().getInt(StarService.KEY_PANO_ACTION, 0)]);
        if (panoLongValue != null) panoLongValue.setText(
                StarService.ACTION_NAMES[prefs().getInt(StarService.KEY_PANO_LONG, 0)]);
        if (panoDoubleValue != null) panoDoubleValue.setText(
                StarService.ACTION_NAMES[prefs().getInt(StarService.KEY_PANO_DOUBLE, 0)]);
        if (cameraValue != null) {
            String cid = prefs().getString(CameraOverlay.KEY_CAMERA_ID, null);
            cameraValue.setText("Camera " + (cid == null ? CameraOverlay.DEFAULT_CAMERA_ID : cid));
        }
        if (languageValue != null) languageValue.setText(arabic() ? "العربية" : "English");
        if (regenValue != null) regenValue.setText(
                String.valueOf(prefs().getInt(StarService.KEY_REGEN_CUSTOM, 100)));
        if (regenLowValue != null) regenLowValue.setText(
                String.valueOf(prefs().getInt(StarService.KEY_REGEN_LOW, 20)));
        if (themeValue != null) {
            String[] names = {"Auto", "Dark", "Light"};
            themeValue.setText(names[prefs().getInt("theme_mode", 0)]);
        }
        if (designValue != null) {
            int dm2 = prefs().getInt("design_mode", 0);
            designValue.setText(dm2 == 1 ? t("Tesla", "تسلا")
                    : dm2 == 2 ? t("Liquid Glass", "الزجاج السائل") : t("iCAUR", "iCAUR"));
        }
        refreshStatus();
        refreshLog();
    }

    private void shareLog() {
        StringBuilder sb = new StringBuilder();
        synchronized (StarService.LOG) {
            for (String line : StarService.LOG) sb.append(line).append('\n');
        }
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, "ICF log");
        i.putExtra(Intent.EXTRA_TEXT, sb.toString());
        try {
            startActivity(Intent.createChooser(i, "Share ICF log"));
        } catch (Exception e) {
            StarService.log("share log failed: " + e);
            android.widget.Toast.makeText(this,
                    t("No app available to share the log",
                            "ما في تطبيق متاح لمشاركة السجل"),
                    android.widget.Toast.LENGTH_LONG).show();
        }
    }
}

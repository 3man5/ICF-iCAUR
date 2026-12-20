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
    private Switch serviceSwitch, autoParkSwitch, fuelPromptSwitch, blockSwitch, popupSwitch, logSwitch;
    private LinearLayout logCard;
    private TextView regenValue, regenLowValue, languageValue, updateValue;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean pendingBlock, pendingPopup, suppressBlockListener;

    static int BG, CARD, TEXT, DIM, ROW, ROW_SEL, DIALOG_BG, BORDER, WARN;
    static int AMBER; // OEM primary blue: #008CFF light / #1A75FF night
    static boolean darkTheme = true;

    private void initPalette() {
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
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        if (arabic()) root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackground(rounded(DIALOG_BG, dp(13)));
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
            confirm.setBackground(rounded(AMBER, dp(11)));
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
            cancel.setBackground(rounded(
                    darkTheme ? Color.argb(26, 255, 255, 255) : Color.argb(13, 0, 0, 0), dp(11)));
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
        dialog.show();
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

    private int dp(int v) { return (int) (v * 1.45f * getResources().getDisplayMetrics().density); }
    private SharedPreferences prefs() { return getSharedPreferences(StarService.PREFS, Context.MODE_PRIVATE); }

    private android.graphics.drawable.StateListDrawable tileBg() {
        android.graphics.drawable.StateListDrawable d =
                new android.graphics.drawable.StateListDrawable();
        d.addState(new int[]{android.R.attr.state_pressed}, rounded(ROW_SEL, dp(11)));
        d.addState(new int[]{android.R.attr.state_focused}, rounded(ROW_SEL, dp(11)));
        d.addState(new int[]{}, rounded(ROW, dp(11)));
        return d;
    }

    private GradientDrawable rounded(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size * 1.5f);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private LinearLayout card(String title) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(0, dp(6), 0, 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(28);
        c.setLayoutParams(lp);
        TextView h = text(title, 17, DIM, false);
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
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(30), dp(24), dp(30), dp(36));
        if (arabic()) root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout rightRoot = root;
        View contentView;
        if (landscape) {
            LinearLayout columns = new LinearLayout(this);
            columns.setOrientation(LinearLayout.HORIZONTAL);
            columns.setBackgroundColor(BG);
            if (arabic()) columns.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            ScrollView leftScroll = new ScrollView(this);
            leftScroll.setBackgroundColor(BG);
            leftScroll.addView(root);
            leftScroll.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            columns.addView(leftScroll);
            rightRoot = new LinearLayout(this);
            rightRoot.setOrientation(LinearLayout.VERTICAL);
            rightRoot.setPadding(dp(10), dp(24), dp(30), dp(36));
            if (arabic()) rightRoot.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            ScrollView rightScroll = new ScrollView(this);
            rightScroll.setBackgroundColor(BG);
            rightScroll.addView(rightRoot);
            rightScroll.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1.15f));
            columns.addView(rightScroll);
            contentView = columns;
        } else {
            ScrollView scroll = new ScrollView(this);
            scroll.setBackgroundColor(BG);
            scroll.addView(root);
            contentView = scroll;
        }

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView badge = text("ICF", 20, Color.rgb(247, 181, 0), true);
        badge.setPadding(dp(6), dp(6), dp(6), dp(6));
        header.addView(badge);
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(dp(18), 0, 0, 0);
        titles.addView(text("iCAUR Custom Feature", 24, TEXT, false));
        titles.addView(text("Star button  •  short, long & double  •  by GHD", 16, DIM, false));
        header.addView(titles);
        View hSpacer = new View(this);
        hSpacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        header.addView(hSpacer);
        TextView close = text("✕", 30, DIM, true);
        close.setContentDescription("Close ICF");
        close.setFocusable(true);
        close.setPadding(dp(18), dp(10), dp(18), dp(10));
        close.setBackground(rounded(ROW, dp(11)));
        close.setOnClickListener(v -> finish());
        header.addView(close);
        root.addView(header);

        // Status card
        LinearLayout statusCard = card(t("Status", "الحالة"));
        statusView = text("service off", 19, TEXT, false);
        statusView.setBackground(rounded(ROW, dp(11)));
        statusView.setPadding(dp(20), dp(16), dp(20), dp(16));
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stlp.topMargin = dp(10);
        statusView.setLayoutParams(stlp);
        statusCard.addView(statusView);
        chipsView = text("", 15, DIM, false);
        chipsView.setPadding(0, dp(10), 0, 0);
        statusCard.addView(chipsView);
        oemView = text("", 17, DIM, false);
        oemView.setPadding(0, dp(6), 0, 0);
        statusCard.addView(oemView);
        root.addView(statusCard);

        // Star button card
        LinearLayout starCard = card(t("Steering wheel custom key", "زر عجلة القيادة المخصص"));
        shortValue = actionRow(starCard, t("Short press", "ضغطة قصيرة"), StarService.KEY_ACTION);
        longValue = actionRow(starCard, t("Long press  (hold 0.8s)", "ضغطة طويلة (0.8 ثانية)"), StarService.KEY_ACTION_LONG);
        doubleValue = actionRow(starCard, t("Double press  (2 quick clicks)", "ضغطة مزدوجة"), StarService.KEY_ACTION_DOUBLE);
        root.addView(starCard);

        // Automation card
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
        regenLowValue = actionRow(autoCard, t("Energy recovery low level", "مستوى استعادة الطاقة المنخفض"), "regen_low");
        regenValue = actionRow(autoCard, t("Energy recovery custom level", "مستوى استعادة الطاقة المخصص"), "regen_custom");
        logSwitch = switchRow(autoCard, t("Show log", "إظهار السجل"), t("Diagnostic log at the bottom", "سجل التشخيص في الأسفل"));
        themeValue = actionRow(autoCard, t("Appearance", "المظهر"), "theme_mode");
        actionRow(autoCard, t("About ICF", "حول ICF"), "about").setText("GHD");
        actionRow(autoCard, t("Disclaimer", "إخلاء المسؤولية"), "disclaimer").setText(t("View", "عرض"));
        languageValue = actionRow(autoCard, t("Language", "اللغة"), "language");
        actionRow(autoCard, t("Export settings", "تصدير الإعدادات"), "export").setText(t("Share", "مشاركة"));
        actionRow(autoCard, t("Reset settings", "إعادة تعيين الإعدادات"), "reset").setText(t("Reset", "تعيين"));
        updateValue = actionRow(autoCard, t("Check for updates", "التحقق من التحديثات"), "update");
        updateValue.setText("v0.5.5 Beta");
        rightRoot.addView(autoCard);

        // Test card
        LinearLayout testCard = card(t("Test", "اختبار"));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(12), 0, 0);
        row.addView(testButton(t("Test short", "اختبار القصيرة"), StarService.KEY_ACTION));
        View spacer = new View(this);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(dp(14), 1));
        row.addView(spacer);
        row.addView(testButton(t("Test long", "اختبار الطويلة"), StarService.KEY_ACTION_LONG));
        View spacer2 = new View(this);
        spacer2.setLayoutParams(new LinearLayout.LayoutParams(dp(14), 1));
        row.addView(spacer2);
        row.addView(testButton(t("Test double", "اختبار المزدوجة"), StarService.KEY_ACTION_DOUBLE));
        testCard.addView(row);
        rightRoot.addView(testCard);

        // Log card (hidden by default)
        logCard = card(t("Log", "السجل"));
        logCard.setVisibility(prefs().getBoolean(StarService.KEY_SHOW_LOG, false)
                ? View.VISIBLE : View.GONE);
        logView = text("", 15, DIM, false);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setTextIsSelectable(true);
        logView.setPadding(0, dp(10), 0, 0);
        logCard.addView(logView);
        Button share = new Button(this);
        share.setText(t("Share log", "مشاركة السجل"));
        share.setTextSize(27);
        share.setTextColor(Color.WHITE);
        share.setBackground(rounded(AMBER, dp(11)));
        share.setPadding(dp(20), dp(12), dp(20), dp(12));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(14);
        share.setLayoutParams(slp);
        share.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { shareLog(); }
        });
        LinearLayout logBtns = new LinearLayout(this);
        logBtns.setOrientation(LinearLayout.HORIZONTAL);
        logBtns.addView(share);
        Button clear = new Button(this);
        clear.setText(t("Clear log", "مسح السجل"));
        clear.setTextSize(27);
        clear.setTextColor(TEXT);
        clear.setBackground(tileBg());
        clear.setPadding(dp(20), dp(12), dp(20), dp(12));
        LinearLayout.LayoutParams clp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp2.topMargin = dp(14);
        clp2.leftMargin = dp(14);
        clear.setLayoutParams(clp2);
        clear.setOnClickListener(v -> {
            synchronized (StarService.LOG) { StarService.LOG.clear(); }
            refreshLog();
        });
        logBtns.addView(clear);
        logCard.addView(logBtns);
        rightRoot.addView(logCard);

        TextView disclaimer = text("Use at your own responsibility. "
                + "ICF is an unofficial modification, not affiliated with iCAR/Chery. "
                + "The owner (GHD) is not responsible for any damage, malfunction, "
                + "or warranty issues resulting from its use. Test only while parked.",
                15, WARN, false);
        disclaimer.setGravity(Gravity.CENTER);
        disclaimer.setPadding(dp(10), dp(30), dp(10), 0);
        rightRoot.addView(disclaimer);
        TextView owner = text("ICF  •  Owner: GHD  •  v0.5.5 Beta  •  About", 16, DIM, false);
        owner.setOnClickListener(v -> showAbout());
        owner.setGravity(Gravity.CENTER);
        owner.setPadding(0, dp(26), 0, 0);
        rightRoot.addView(owner);
        android.widget.FrameLayout frame = new android.widget.FrameLayout(this);
        GradientDrawable popupBg = rounded(BG, dp(13));
        frame.setBackground(popupBg);
        frame.setClipToOutline(true);
        frame.addView(contentView);
        setContentView(frame);
        if (getWindow() != null) {
            android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
            getWindow().setLayout((int) (dm.widthPixels * 0.94),
                    (int) (dm.heightPixels * 0.94));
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
        row.setPadding(0, dp(22), 0, dp(22));
        row.setBackground(tileBg());
        row.setFocusable(true);
        row.setMinimumHeight(dp(64));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        row.setLayoutParams(lp);
        TextView l = text("   " + label, 22, TEXT, true);
        l.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(l);
        final TextView value = text("", 19, DIM, false);
        value.setSingleLine(true);
        value.setEllipsize(android.text.TextUtils.TruncateAt.END);
        value.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.34));
        row.addView(value);
        TextView chev = text("   ›   ", 30, DIM, false);
        row.addView(chev);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
                if ("theme_mode".equals(prefKey)) showThemePicker();
                else if ("about".equals(prefKey)) showAbout();
                else if ("disclaimer".equals(prefKey)) showDisclaimer();
                else if ("language".equals(prefKey)) showLanguagePicker();
                else if ("export".equals(prefKey)) exportSettings();
                else if ("reset".equals(prefKey)) confirmReset();
                else if ("update".equals(prefKey)) checkForUpdates();
                else if ("regen_custom".equals(prefKey)) showRegenPicker(false);
                else if ("regen_low".equals(prefKey)) showRegenPicker(true);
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
        row.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        row.setLayoutParams(lp);
        TextView name = text(label, 19, selected ? TEXT : DIM, false);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(name);
        TextView radio = text(selected ? "\u25cf" : "\u25cb", 22, selected ? AMBER : DIM, false);
        row.addView(radio);
        nameOut[idx] = name;
        radioOut[idx] = radio;
        return row;
    }

    private void updateRadioRows(TextView[] names, TextView[] radios, int selected) {
        for (int j = 0; j < names.length; j++) {
            names[j].setTextColor(j == selected ? TEXT : DIM);
            radios[j].setText(j == selected ? "\u25cf" : "\u25cb");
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
        minus.setBackground(rounded(ROW, dp(11)));
        minus.setLayoutParams(new LinearLayout.LayoutParams(dp(64), dp(56)));
        Button plus = new Button(this);
        plus.setText("+");
        plus.setTextSize(28);
        plus.setTextColor(TEXT);
        plus.setBackground(rounded(ROW, dp(11)));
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

    private void checkForUpdates() {
        if (updateValue != null) updateValue.setText(t("Checking...", "جارٍ التحقق..."));
        new Thread(() -> {
            String latest = null;
            String url = "https://github.com/3man5/ICF-iCAUR/releases/latest";
            try {
                java.net.HttpURLConnection c = (java.net.HttpURLConnection)
                        new java.net.URL("https://api.github.com/repos/3man5/ICF-iCAUR/releases/latest")
                                .openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                c.setRequestProperty("Accept", "application/vnd.github+json");
                c.setRequestProperty("User-Agent", "ICF-Android");
                java.io.BufferedReader r = new java.io.BufferedReader(
                        new java.io.InputStreamReader(c.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = r.readLine()) != null) sb.append(line);
                r.close();
                String body = sb.toString();
                java.util.regex.Matcher m = java.util.regex.Pattern
                        .compile("\"tag_name\"\\s*:\\s*\"v?([0-9.]+)(?:-[A-Za-z]+)?\"").matcher(body);
                if (m.find()) latest = m.group(1);
                java.util.regex.Matcher u = java.util.regex.Pattern
                        .compile("\"browser_download_url\"\\s*:\\s*\"([^\"]+\\.apk)\"").matcher(body);
                if (u.find()) url = u.group(1);
            } catch (Exception e) {
                StarService.log("update check failed: " + e);
            }
            final String found = latest;
            final String downloadUrl = url;
            handler.post(() -> {
                if (updateValue != null) updateValue.setText("v0.5.5 Beta");
                if (found == null) {
                    showOemDialog(t("Check for updates", "التحقق من التحديثات"),
                            messageView(t("Could not check for updates. "
                                    + "Check the internet connection and try again.",
                                    "تعذر التحقق من التحديثات.")),
                            t("Close", "إغلاق"), null, null, null, true);
                } else if (compareVersions(found, "0.5.5") > 0) {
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
                                try {
                                    startActivity(new Intent(Intent.ACTION_VIEW,
                                            Uri.parse(downloadUrl)));
                                } catch (Exception e) {
                                    StarService.log("open download failed: " + e);
                                }
                            }, null, true);
                } else {
                    showOemDialog(t("Check for updates", "التحقق من التحديثات"),
                            messageView(t("You are on the latest version (v0.5.5 Beta).",
                                    "أنت على أحدث إصدار (v0.5.5 Beta).")),
                            t("Close", "إغلاق"), null, null, null, true);
                }
            });
        }).start();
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
        return "Short press";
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
            String group = i == 0 ? "" : (i <= 2 ? "ICF  \u2022  " : "OEM  \u2022  ");
            String[] icons = {"\u2014  ", "\u26fd  ", "\ud83d\udca1  ", "\ud83c\udd7f  ",
                    "\u2668  ", "\u2668  ", "\u2744  ", "\ud83d\udd12  ", "\u2744  ", "\u267b  "};
            String[] arNames = {"لا شيء", "فتح غطاء الوقود", "تبديل المصابيح إيقاف/عودة",
                    "الركن التلقائي (APA)", "تدفئة عجلة القيادة", "تدفئة مقعد السائق",
                    "تهوية مقعد السائق", "قفل نوافذ الركاب", "إزالة ضباب الزجاج",
                    "استعادة الطاقة منخفض/مخصص"};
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
        row.setPadding(dp(20), dp(14), dp(20), dp(14));
        row.setBackground(tileBg());
        row.setMinimumHeight(dp(72));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(10);
        row.setLayoutParams(rlp);
        Switch sw = new Switch(this);
        sw.setScaleX(1.7f);
        sw.setScaleY(1.7f);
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
                new int[]{AMBER,
                        darkTheme ? Color.argb(90, 160, 90, 90) : Color.argb(90, 200, 120, 120),
                        darkTheme ? Color.rgb(105, 72, 72) : Color.rgb(222, 190, 190)}));
        sw.setThumbTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{Color.WHITE,
                        darkTheme ? Color.rgb(200, 200, 205) : Color.WHITE}));
        sw.setTag(row);
        row.addView(sw);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(18), 0, 0, 0);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        texts.addView(text(label, 20, TEXT, false));
        texts.addView(text(sub, 15, DIM, false));
        row.addView(texts);
        parent.addView(row);
        return sw;
    }

    private Button testButton(String label, final String prefKey) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(26);
        b.setTextColor(TEXT);
        b.setBackground(tileBg());
        b.setMinimumHeight(dp(60));
        b.setPadding(dp(24), dp(20), dp(24), dp(20));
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
            GradientDrawable bg = rounded(darkTheme
                    ? Color.argb(46, 26, 117, 255) : Color.argb(36, 0, 140, 255), dp(11));
            bg.setStroke(dp(1), AMBER);
            row.setBackground(bg);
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
        if (languageValue != null) languageValue.setText(arabic() ? "العربية" : "English");
        if (regenValue != null) regenValue.setText(
                String.valueOf(prefs().getInt(StarService.KEY_REGEN_CUSTOM, 100)));
        if (regenLowValue != null) regenLowValue.setText(
                String.valueOf(prefs().getInt(StarService.KEY_REGEN_LOW, 20)));
        if (themeValue != null) {
            String[] names = {"Auto", "Dark", "Light"};
            themeValue.setText(names[prefs().getInt("theme_mode", 0)]);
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
        startActivity(Intent.createChooser(i, "Share ICF log"));
    }
}

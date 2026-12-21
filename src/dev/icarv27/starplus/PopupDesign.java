package dev.icarv27.starplus;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Shared modern popup design for the overlay service and the no-overlay
 * PopupActivity fallback, so both paths look identical.
 *
 * Theme follows the app appearance setting: Auto uses the car's
 * light/dark (uiMode), Dark and Light force that mode.
 */
final class PopupDesign {
    private PopupDesign() {}

    static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(StarService.PREFS, Context.MODE_PRIVATE);
    }

    static boolean isDark(Context c) {
        int mode = prefs(c).getInt("theme_mode", 0); // 0 auto, 1 dark, 2 light
        if (mode == 1) return true;
        if (mode == 2) return false;
        return (c.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    /** Design setting: 0 = iCAUR, 1 = Tesla, 2 = Liquid Glass. */
    static int designMode(Context c) { return prefs(c).getInt("design_mode", 0); }
    static boolean isTeslaDesign(Context c) { return designMode(c) == 1; }
    static boolean isLiquidDesign(Context c) { return designMode(c) == 2; }
    static boolean isAnimatedDesign(Context c) { return designMode(c) != 0; }

    private static boolean arabic(Context c) {
        return prefs(c).getInt("language", 0) == 1;
    }

    private static final class Palette {
        final boolean dark, tesla, liquid;
        int bgTop, bgBottom, border, chipBg, track;
        final int text, dim;
        int accent, accent2;

        Palette(boolean dark, boolean tesla) { this(dark, tesla, false); }
        Palette(boolean dark, boolean tesla, boolean liquid) {
            this.dark = dark;
            this.tesla = tesla;
            this.liquid = liquid;
            if (dark) {
                bgTop = Color.rgb(27, 32, 43);
                bgBottom = Color.rgb(13, 16, 22);
                text = Color.rgb(245, 247, 252);
                dim = Color.argb(178, 226, 232, 245);
                border = Color.argb(46, 255, 255, 255);
                chipBg = Color.argb(30, 255, 255, 255);
                accent = Color.rgb(26, 117, 255);
                accent2 = Color.rgb(0, 190, 255);
                track = Color.argb(38, 255, 255, 255);
            } else {
                bgTop = Color.rgb(255, 255, 255);
                bgBottom = Color.rgb(237, 242, 249);
                text = Color.rgb(20, 24, 32);
                dim = Color.argb(166, 35, 45, 62);
                border = Color.argb(28, 15, 35, 70);
                chipBg = Color.argb(20, 0, 110, 255);
                accent = Color.rgb(0, 122, 255);
                accent2 = Color.rgb(0, 176, 240);
                track = Color.argb(30, 15, 35, 70);
            }
            if (liquid) {
                // True liquid glass: transparent water-like surface, bright rim
                bgTop = Color.argb(dark ? 64 : 96, 255, 255, 255);
                bgBottom = Color.argb(dark ? 28 : 48, 190, 230, 255);
                border = Color.argb(150, 255, 255, 255);
                chipBg = Color.argb(52, 255, 255, 255);
                accent = Color.rgb(0, 150, 255);
                accent2 = Color.rgb(0, 220, 230);
                track = Color.argb(52, 255, 255, 255);
            } else if (tesla) {
                // Tesla minimal: flat dark grey / white, one blue accent
                bgTop = bgBottom = dark ? Color.rgb(35, 38, 45) : Color.WHITE;
                border = dark ? Color.argb(31, 255, 255, 255) : Color.argb(20, 0, 0, 0);
                chipBg = dark ? Color.rgb(46, 50, 58) : Color.rgb(238, 238, 238);
                accent = accent2 = Color.rgb(62, 106, 225); // Tesla blue
                track = dark ? Color.argb(46, 255, 255, 255) : Color.argb(31, 0, 0, 0);
            }
        }
    }

    private static Drawable cardBg(Context c, Palette p, int radiusDp) {
        if (p.liquid) return glassCard(c, p.dark, dp(c, radiusDp), true);
        if (p.tesla) return teslaCard(c, p.dark, dp(c, radiusDp), true);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{p.bgTop, p.bgBottom});
        bg.setCornerRadius(dp(c, radiusDp));
        bg.setStroke(Math.max(1, dp(c, 1)), p.border);
        return bg;
    }

    /** Tesla flat card surface, shared with the main screen. */
    static Drawable teslaCard(Context c, boolean dark, float radiusPx, boolean strong) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(dark ? (strong ? Color.rgb(35, 38, 45) : Color.rgb(29, 32, 39))
                : (strong ? Color.WHITE : Color.rgb(244, 244, 244)));
        g.setCornerRadius(radiusPx);
        g.setStroke(Math.max(1, dp(c, 1)),
                dark ? Color.argb(31, 255, 255, 255) : Color.argb(20, 0, 0, 0));
        return g;
    }

    /** Liquid glass surface: transparent gradient, specular top edge, bright rim. */
    static Drawable glassCard(Context c, boolean dark, float radiusPx, boolean strong) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.argb(strong ? 78 : 52, 255, 255, 255),
                        Color.argb(strong ? 34 : 22, 180, 225, 255),
                        Color.argb(strong ? 52 : 30, 255, 255, 255)});
        g.setCornerRadius(radiusPx);
        g.setStroke(Math.max(1, dp(c, 1)), Color.argb(150, 255, 255, 255));
        return g;
    }

    /** Liquid glass primary: translucent cyan-blue water gradient. */
    static Drawable glassPrimary(Context c, float radiusPx, boolean pressed) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                pressed ? new int[]{Color.argb(220, 0, 120, 240), Color.argb(220, 0, 190, 220)}
                        : new int[]{Color.argb(200, 0, 150, 255), Color.argb(200, 0, 220, 230)});
        g.setCornerRadius(radiusPx);
        g.setStroke(Math.max(1, dp(c, 1)), Color.argb(170, 255, 255, 255));
        return g;
    }

    /** Tesla primary button: flat blue. */
    static Drawable teslaPrimary(Context c, boolean dark, float radiusPx, boolean pressed) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(pressed ? Color.rgb(52, 87, 201) : Color.rgb(62, 106, 225));
        g.setCornerRadius(radiusPx);
        return g;
    }

    /** Calm Tesla entrance: fade + slide + slight expand. */
    static void animateIn(final View v, final boolean animated, final boolean banner) {
        if (!animated) return;
        final boolean liquid = isLiquidDesign(v.getContext());
        v.setAlpha(0f);
        v.setTranslationY(banner ? -dp(v.getContext(), 18) : dp(v.getContext(), 24));
        if (!banner) { v.setScaleX(0.96f); v.setScaleY(0.96f); }
        v.post(() -> v.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setDuration(banner ? 260 : 320)
                .setInterpolator(new android.view.animation.DecelerateInterpolator())
                .start());
    }

    /** Calm Tesla exit, then run the removal. */
    static void animateOut(final View v, boolean animated, final Runnable done) {
        if (!animated || v == null) { if (done != null) done.run(); return; }
        v.animate().alpha(0f).translationY(-dp(v.getContext(), 12))
                .setDuration(200)
                .setInterpolator(new android.view.animation.AccelerateInterpolator())
                .withEndAction(() -> { if (done != null) done.run(); })
                .start();
    }

    private static GradientDrawable rounded(Context c, int color, int radiusDp) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(c, radiusDp));
        return bg;
    }

    private static TextView text(Context c, String s, int sp, int color, boolean bold) {
        TextView tv = new TextView(c);
        tv.setText(s);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        tv.setTypeface(Typeface.create("sans-serif-medium",
                bold ? Typeface.BOLD : Typeface.NORMAL));
        tv.setIncludeFontPadding(false);
        return tv;
    }

    /** Top-left state banner. Wrapper padding leaves room for the card shadow. */
    static View banner(Context c, String msg) {
        Palette p = new Palette(isDark(c), isTeslaDesign(c), isLiquidDesign(c));
        FrameLayout wrap = new FrameLayout(c);
        wrap.setPadding(dp(c, 14), dp(c, 14), dp(c, 14), dp(c, 14));

        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        card.setBackground(cardBg(c, p, (p.liquid || p.tesla) ? 12 : 22));
        card.setElevation(dp(c, 14));
        card.setPadding(dp(c, p.tesla ? 22 : 18), dp(c, 15), dp(c, p.tesla ? 26 : 22), dp(c, 15));

        View dot = new View(c);
        GradientDrawable dotBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{p.accent2, p.accent});
        dotBg.setShape(GradientDrawable.OVAL);
        dot.setBackground(dotBg);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(c, 13), dp(c, 13));
        dotLp.setMarginEnd(dp(c, 14));
        dot.setLayoutParams(dotLp);
        card.addView(dot);

        TextView tv = text(c, msg, 27, p.text, true);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        int screenW = c.getResources().getDisplayMetrics().widthPixels;
        tv.setMaxWidth(Math.min(dp(c, 560), (int) (screenW * 0.62f)));
        card.addView(tv);

        wrap.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        animateIn(card, p.tesla || p.liquid, true);
        return wrap;
    }

    /** Modern movable fuel-flap prompt with a big fuel-pump icon. */
    static View fuelPrompt(Context c, final Runnable onOpen, final Runnable onClose) {
        final Palette p = new Palette(isDark(c), isTeslaDesign(c), isLiquidDesign(c));
        final boolean ar = arabic(c);

        FrameLayout wrap = new FrameLayout(c);
        wrap.setPadding(dp(c, 18), dp(c, 18), dp(c, 18), dp(c, 18));

        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        if (ar) card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        card.setBackground(cardBg(c, p, (p.liquid || p.tesla) ? 18 : 34));
        card.setElevation(dp(c, 18));
        card.setPadding(dp(c, 24), dp(c, 20), dp(c, 24), dp(c, 20));
        int screenW = c.getResources().getDisplayMetrics().widthPixels;
        int cardW = Math.min(dp(c, 384), (int) (screenW * 0.84f));

        // Header: parked chip + close button
        LinearLayout header = new LinearLayout(c);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView chip = text(c, ar ? "وضع الوقوف" : "PARKED", 14,
                p.dark ? Color.rgb(120, 200, 255) : p.accent, true);
        if (!ar) chip.setLetterSpacing(0.12f); // letter-spacing breaks Arabic joining
        chip.setBackground(p.liquid ? glassCard(c, p.dark, dp(c, 12), false) : (p.tesla ? teslaCard(c, p.dark, dp(c, 12), false) : rounded(c, p.chipBg, 999)));
        chip.setPadding(dp(c, 14), dp(c, 7), dp(c, 14), dp(c, 7));
        header.addView(chip);
        View spacer = new View(c);
        header.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
        Button close = new Button(c);
        close.setText("\u00d7");
        close.setTextSize(30);
        close.setTextColor(p.dim);
        close.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        close.setIncludeFontPadding(false);
        close.setMinWidth(0);
        close.setMinHeight(0);
        close.setPadding(0, 0, 0, dp(c, 3));
        if (p.tesla) {
            close.setBackground(teslaCard(c, p.dark, dp(c, 12), false));
        } else {
            GradientDrawable closeBg = new GradientDrawable();
            closeBg.setShape(GradientDrawable.OVAL);
            closeBg.setColor(p.chipBg);
            close.setBackground(closeBg);
        }
        close.setContentDescription(ar ? "إغلاق" : "Close");
        close.setOnClickListener(v -> { if (onClose != null) onClose.run(); });
        header.addView(close, new LinearLayout.LayoutParams(dp(c, 48), dp(c, 48)));
        card.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Big modern fuel-pump icon in a gradient disc
        FrameLayout iconBox = new FrameLayout(c);
        GradientDrawable disc = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{p.accent2, p.accent});
        disc.setShape(GradientDrawable.OVAL);
        if (p.tesla) disc.setStroke(Math.max(1, dp(c, 1)), Color.argb(180, 255, 255, 255));
        if (!p.tesla) iconBox.setBackground(disc);
        iconBox.setElevation(dp(c, 10));
        FuelIconView icon = new FuelIconView(c, p.tesla && !p.dark ? Color.rgb(23, 26, 32) : Color.WHITE);
        icon.setContentDescription(ar ? "غطاء الوقود" : "Fuel flap");
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(dp(c, 82), dp(c, 82));
        iconLp.gravity = Gravity.CENTER;
        iconBox.addView(icon, iconLp);
        LinearLayout.LayoutParams iconBoxLp = new LinearLayout.LayoutParams(dp(c, 112), dp(c, 112));
        iconBoxLp.topMargin = dp(c, 10);
        iconBoxLp.bottomMargin = dp(c, 16);
        card.addView(iconBox, iconBoxLp);

        TextView title = text(c, ar ? "فتح غطاء الوقود؟" : "Open fuel flap?", 31, p.text, true);
        title.setGravity(Gravity.CENTER);
        card.addView(title);

        TextView subtitle = text(c,
                ar ? "اضغط الزر لفتح غطاء البترول" : "Tap the button to open the fuel door",
                17, p.dim, false);
        subtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(c, 8);
        card.addView(subtitle, subLp);

        Button open = new Button(c);
        open.setText(ar ? "فتح غطاء الوقود" : "Open fuel flap");
        open.setTextSize(27);
        open.setTextColor(Color.WHITE);
        open.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        open.setAllCaps(false);
        GradientDrawable btnNormal = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{p.accent, p.accent2});
        btnNormal.setCornerRadius(dp(c, 24));
        GradientDrawable btnPressed = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.rgb(0, 92, 220), Color.rgb(0, 150, 225)});
        btnPressed.setCornerRadius(dp(c, 24));
        StateListDrawable btnBg = new StateListDrawable();
        if (p.liquid) {
            btnBg.addState(new int[]{android.R.attr.state_pressed},
                    glassPrimary(c, dp(c, 12), true));
            btnBg.addState(new int[]{}, glassPrimary(c, dp(c, 12), false));
        } else if (p.tesla) {
            btnBg.addState(new int[]{android.R.attr.state_pressed},
                    teslaPrimary(c, p.dark, dp(c, 12), true));
            btnBg.addState(new int[]{}, teslaPrimary(c, p.dark, dp(c, 12), false));
        } else {
            btnBg.addState(new int[]{android.R.attr.state_pressed}, btnPressed);
            btnBg.addState(new int[]{}, btnNormal);
        }
        open.setBackground(btnBg);
        open.setElevation(dp(c, 8));
        open.setOnClickListener(v -> { if (onOpen != null) onOpen.run(); });
        if (p.tesla || p.liquid) {
            open.setOnTouchListener((v, e) -> {
                if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                    v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start();
                } else if (e.getAction() == android.view.MotionEvent.ACTION_UP
                        || e.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(140).start();
                }
                return false;
            });
        }
        LinearLayout.LayoutParams openLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 80));
        openLp.topMargin = dp(c, 20);
        card.addView(open, openLp);

        // 15-second countdown bar
        FrameLayout track = new FrameLayout(c);
        track.setBackground(rounded(c, p.track, 999));
        final View fill = new View(c);
        GradientDrawable fillBg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{p.accent, p.accent2});
        fillBg.setCornerRadius(dp(c, 999));
        fill.setBackground(fillBg);
        track.addView(fill, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams trackLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 5));
        trackLp.topMargin = dp(c, 18);
        card.addView(track, trackLp);
        final ValueAnimator countdown = ValueAnimator.ofFloat(1f, 0f);
        countdown.setDuration(15000);
        countdown.setInterpolator(new LinearInterpolator());
        countdown.addUpdateListener(a -> fill.setScaleX((Float) a.getAnimatedValue()));
        fill.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {
                v.post(() -> v.setPivotX(ar ? v.getWidth() : 0f));
                countdown.start();
            }
            @Override public void onViewDetachedFromWindow(View v) {
                countdown.cancel();
            }
        });

        TextView hint = text(c,
                ar ? "اسحب للتحريك  •  إغلاق تلقائي خلال 15 ثانية"
                        : "Drag to move  •  closes in 15 seconds",
                14, p.dim, false);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintLp.topMargin = dp(c, 10);
        card.addView(hint, hintLp);

        wrap.addView(card, new FrameLayout.LayoutParams(
                cardW, ViewGroup.LayoutParams.WRAP_CONTENT));
        animateIn(card, p.tesla || p.liquid, false);
        return wrap;
    }

    /**
     * Material Symbols "local_gas_station" rounded icon (Google, Apache 2.0),
     * approved by the user from the icon options sheet. Drawn as the exact
     * 24x24 vector path, filled white on the blue disc.
     */
    private static final class FuelIconView extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        FuelIconView(Context c, int color) {
            super(c);
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(color);
            Path p = path;
            p.moveTo(4f, 20f);
            p.lineTo(4f, 5f);
            p.quadTo(4f, 4.175f, 4.588f, 3.588f);
            p.quadTo(5.176f, 3.001f, 6f, 3f);
            p.lineTo(12f, 3f);
            p.quadTo(12.825f, 3f, 13.413f, 3.588f);
            p.quadTo(14.001f, 4.176f, 14f, 5f);
            p.lineTo(14f, 12f);
            p.lineTo(15f, 12f);
            p.quadTo(15.825f, 12f, 16.413f, 12.588f);
            p.quadTo(17.001f, 13.176f, 17f, 14f);
            p.lineTo(17f, 18.5f);
            p.quadTo(17f, 18.925f, 17.288f, 19.213f);
            p.quadTo(17.576f, 19.501f, 18f, 19.5f);
            p.quadTo(18.424f, 19.499f, 18.713f, 19.212f);
            p.quadTo(19.002f, 18.925f, 19f, 18.5f);
            p.lineTo(19f, 11.3f);
            p.quadTo(18.775f, 11.425f, 18.525f, 11.463f);
            p.quadTo(18.275f, 11.501f, 18f, 11.5f);
            p.quadTo(16.95f, 11.5f, 16.225f, 10.775f);
            p.quadTo(15.5f, 10.05f, 15.5f, 9f);
            p.quadTo(15.5f, 8.2f, 15.938f, 7.563f);
            p.quadTo(16.376f, 6.926f, 17.1f, 6.65f);
            p.lineTo(15.525f, 5.075f);
            p.quadTo(15.3f, 4.85f, 15.3f, 4.55f);
            p.quadTo(15.3f, 4.25f, 15.525f, 4.025f);
            p.quadTo(15.725f, 3.825f, 16.038f, 3.812f);
            p.quadTo(16.351f, 3.799f, 16.575f, 4f);
            p.lineTo(19.75f, 7.1f);
            p.quadTo(20.125f, 7.475f, 20.313f, 7.975f);
            p.quadTo(20.501f, 8.475f, 20.5f, 9f);
            p.lineTo(20.5f, 18.5f);
            p.quadTo(20.5f, 19.55f, 19.775f, 20.275f);
            p.quadTo(19.05f, 21f, 18f, 21f);
            p.quadTo(16.95f, 21f, 16.225f, 20.275f);
            p.quadTo(15.5f, 19.55f, 15.5f, 18.5f);
            p.lineTo(15.5f, 13.5f);
            p.lineTo(14f, 13.5f);
            p.lineTo(14f, 20f);
            p.quadTo(14f, 20.425f, 13.712f, 20.713f);
            p.quadTo(13.424f, 21.001f, 13f, 21f);
            p.lineTo(5f, 21f);
            p.quadTo(4.575f, 21f, 4.288f, 20.712f);
            p.quadTo(4.001f, 20.424f, 4f, 20f);
            p.moveTo(6f, 10f);
            p.lineTo(12f, 10f);
            p.lineTo(12f, 5f);
            p.lineTo(6f, 5f);
            p.close();
            p.moveTo(18f, 10f);
            p.quadTo(18.425f, 10f, 18.713f, 9.712f);
            p.quadTo(19.001f, 9.424f, 19f, 9f);
            p.quadTo(18.999f, 8.576f, 18.712f, 8.288f);
            p.quadTo(18.425f, 8f, 18f, 8f);
            p.quadTo(17.575f, 8f, 17.288f, 8.288f);
            p.quadTo(17.001f, 8.576f, 17f, 9f);
            p.quadTo(16.999f, 9.424f, 17.288f, 9.713f);
            p.quadTo(17.577f, 10.002f, 18f, 10f);
            p.close();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float s = Math.min(getWidth(), getHeight()) / 24f;
            canvas.save();
            canvas.translate((getWidth() - 24f * s) / 2f, (getHeight() - 24f * s) / 2f);
            canvas.scale(s, s);
            canvas.drawPath(path, fill);
            canvas.restore();
        }
    }
}

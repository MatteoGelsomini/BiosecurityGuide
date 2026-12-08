package com.mg.biosecurityguide.android;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;

/** Colours, shapes and shared controls of the Android interface; the values mirror the desktop tokens. */
final class Skin {
    static final int CARD = 18, CONTROL = 14, PILL = 26;
    private final Activity activity;
    final boolean dark;
    final int bg, fg, surface, muted, primary, onPrimary, border, control, tint, highlight, amber, amberTint;

    Skin(Activity activity, boolean dark) {
        this.activity = activity; this.dark = dark;
        // Warm paper and eucalyptus, shared with the launcher icon and the splash background.
        bg = color(dark ? "#0f1412" : "#f6f4ee"); fg = color(dark ? "#e7edea" : "#1b2a26");
        surface = color(dark ? "#171e1b" : "#ffffff"); muted = color(dark ? "#9fb0aa" : "#56655f");
        primary = color(dark ? "#7fd6be" : "#0f5c4d"); onPrimary = color(dark ? "#06231c" : "#ffffff");
        border = color(dark ? "#27322e" : "#e1ddd1"); control = color(dark ? "#3d4c46" : "#c4bfb0");
        tint = color(dark ? "#1b322c" : "#dcebe4"); highlight = color(dark ? "#6b5200" : "#ffe08a");
        amber = color(dark ? "#f3b766" : "#8f4505"); amberTint = color(dark ? "#33270f" : "#fbeed8");
    }
    static int color(String value) { return Color.parseColor(value); }
    int dp(float value) { return Math.round(value * activity.getResources().getDisplayMetrics().density); }

    GradientDrawable shape(int fill, int stroke, int radius) { return shape(fill, stroke, radius, 1); }
    GradientDrawable shape(int fill, int stroke, int radius, int strokeWidth) {
        GradientDrawable drawable = new GradientDrawable(); drawable.setColor(fill); drawable.setCornerRadius(dp(radius));
        if (stroke != Color.TRANSPARENT) drawable.setStroke(dp(strokeWidth), stroke); return drawable;
    }
    /** A rounded surface that shows touch, focus and hover feedback clipped to its own shape. */
    RippleDrawable pressable(int fill, int stroke, int radius) {
        return new RippleDrawable(ColorStateList.valueOf(ripple()), shape(fill, stroke, radius), shape(Color.WHITE, Color.TRANSPARENT, radius));
    }
    /** A rounded surface whose outline and fill mark the checked state of a radio button or checkbox. */
    Drawable selectable(int radius) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_checked}, shape(tint, primary, radius, 2));
        states.addState(new int[0], shape(surface, border, radius));
        return new RippleDrawable(ColorStateList.valueOf(ripple()), states, shape(Color.WHITE, Color.TRANSPARENT, radius));
    }
    private int ripple() { return (primary & 0x00ffffff) | 0x33000000; }

    /** Pill action: filled for the one primary action of a screen, tonal for everything that supports it. */
    Button pill(String label, boolean filled, Runnable action) {
        Button button = new Button(activity); button.setText(label); button.setAllCaps(false); button.setTextSize(15);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); button.setTextColor(filled ? onPrimary : primary);
        button.setStateListAnimator(null); button.setMinHeight(dp(48)); button.setMinimumHeight(dp(48));
        button.setPadding(dp(22), dp(10), dp(22), dp(10)); button.setBackground(pressable(filled ? primary : tint, Color.TRANSPARENT, PILL));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2); params.topMargin = dp(6); params.bottomMargin = dp(6);
        button.setLayoutParams(params); button.setOnClickListener(view -> action.run()); return button;
    }
    /** The launcher icon's green tile and shield, drawn as vectors for the title bar and About. */
    Drawable mark(int size) {
        GradientDrawable tile = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xff14705e, 0xff0c4a3e});
        tile.setCornerRadius(dp(size * 0.3f));
        LayerDrawable layers = new LayerDrawable(new Drawable[]{tile, new GuideIcon("shield", 0xfff6f4ee, dp(size * 0.62f))});
        int inset = dp(size * 0.19f); layers.setLayerInset(1, inset, inset, inset, inset); return layers;
    }
    Drawable hero() {
        GradientDrawable drawable = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{dark ? 0xff17493e : 0xff14705e, dark ? 0xff0c2721 : 0xff0a3f35});
        drawable.setCornerRadius(dp(22)); if (dark) drawable.setStroke(dp(1), border); return drawable;
    }
    /** Bottom-navigation icon with the tinted pill that marks the current destination. */
    Drawable navIcon(String name, boolean active) {
        LayerDrawable layers = new LayerDrawable(new Drawable[]{
            shape(active ? tint : Color.TRANSPARENT, Color.TRANSPARENT, 15), new GuideIcon(name, active ? primary : muted, dp(22))});
        layers.setLayerSize(0, dp(50), dp(30)); layers.setLayerSize(1, dp(22), dp(22)); layers.setLayerGravity(1, Gravity.CENTER); return layers;
    }
}

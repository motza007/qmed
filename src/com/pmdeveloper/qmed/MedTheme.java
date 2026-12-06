package com.pmdeveloper.qmed;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;

/**
 * Dimensional 3D Liquid Glass (Mint-Aqua Ceramic Aurora) Design Tokens for QMed.
 * Combines layered top-sheen highlights, luminous specular borders, tinted elevation shadows,
 * opaque modal surfaces, and smooth tactile press scaling.
 */
public final class MedTheme {
    public static final int LIGHT_BG = Color.parseColor("#EDF7F6");
    public static final int DARK_BG = Color.parseColor("#07131B");

    public static final int LIGHT_TEXT = Color.parseColor("#0F172A");
    public static final int DARK_TEXT = Color.parseColor("#F8FAFC");
    public static final int LIGHT_MUTED = Color.parseColor("#475569");
    public static final int DARK_MUTED = Color.parseColor("#CBD5E1");

    public static final int ACCENT_TEAL = Color.parseColor("#0D9488");
    public static final int ACCENT_CYAN = Color.parseColor("#06B6D4");
    public static final int ACCENT_AMBER = Color.parseColor("#D97706");
    public static final int ACCENT_CORAL = Color.parseColor("#E11D48");

    private MedTheme() {}

    public static int dp(Context ctx, int value) {
        return Math.round(value * ctx.getResources().getDisplayMetrics().density);
    }

    public static int bg(boolean light) { return light ? LIGHT_BG : DARK_BG; }
    public static int textPrimary(boolean light) { return light ? LIGHT_TEXT : DARK_TEXT; }
    public static int textMuted(boolean light) { return light ? LIGHT_MUTED : DARK_MUTED; }
    public static int primary(boolean light) { return light ? ACCENT_TEAL : Color.parseColor("#2DD4BF"); }
    public static int cyan(boolean light) { return light ? Color.parseColor("#0284C7") : Color.parseColor("#38BDF8"); }
    public static int amberTxt(boolean light) { return light ? Color.parseColor("#B45309") : Color.parseColor("#FDE68A"); }

    public static int slotColor(String slot) {
        if (MedModels.SLOT_MORNING.equals(slot)) return Color.parseColor("#0D9488");
        if (MedModels.SLOT_NOON.equals(slot)) return Color.parseColor("#0284C7");
        if (MedModels.SLOT_EVENING.equals(slot)) return Color.parseColor("#EA580C");
        if (MedModels.SLOT_BEDTIME.equals(slot)) return Color.parseColor("#6366F1");
        return ACCENT_TEAL;
    }

    /** Dimensional frosted glass LayerDrawable: translucent gradient body + top glossy inner sheen + specular border. */
    public static Drawable glassSurface(Context ctx, int radiusDp, boolean light) {
        float r = dp(ctx, radiusDp);
        int[] baseCols = light
                ? new int[]{ Color.parseColor("#D8FFFFFF"), Color.parseColor("#A4F8FFFE") }
                : new int[]{ Color.parseColor("#381E3A4A"), Color.parseColor("#200F222E") };
        GradientDrawable base = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, baseCols);
        base.setCornerRadius(r);
        base.setStroke(Math.max(2, dp(ctx, 1)), light ? Color.parseColor("#F2FFFFFF") : Color.parseColor("#54FFFFFF"));

        GradientDrawable sheen = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                light
                        ? new int[]{ Color.parseColor("#66FFFFFF"), Color.parseColor("#00FFFFFF"), Color.parseColor("#00FFFFFF") }
                        : new int[]{ Color.parseColor("#24FFFFFF"), Color.parseColor("#00FFFFFF"), Color.parseColor("#00FFFFFF") });
        sheen.setCornerRadius(r);

        return new LayerDrawable(new Drawable[]{ base, sheen });
    }

    /** Apply 3D floating glass surface + soft ambient/spot tinted elevation shadow. */
    public static void applyGlassDepth(View v, int radiusDp, boolean light, int elevationDp) {
        Context ctx = v.getContext();
        v.setBackground(glassSurface(ctx, radiusDp, light));
        v.setElevation(dp(ctx, elevationDp));
        if (Build.VERSION.SDK_INT >= 28) {
            int shadowCol = light ? Color.parseColor("#3B0D9488") : Color.parseColor("#66000000");
            v.setOutlineAmbientShadowColor(shadowCol);
            v.setOutlineSpotShadowColor(shadowCol);
        }
    }

    /** Subtle scale-down tactile feedback on touch so glass cards & pills feel responsive. */
    public static void attachPressScale(View v) {
        v.setOnTouchListener((view, ev) -> {
            int act = ev.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN) {
                view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start();
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).setDuration(140).start();
            }
            return false;
        });
    }

    /** High-opacity modal surface (>=96%) so underlying schedule text NEVER bleeds through Dialogs. */
    public static GradientDrawable modalSurface(Context ctx, int radiusDp, boolean light) {
        int[] fills = light
                ? new int[]{ Color.parseColor("#FAFFFFFF"), Color.parseColor("#F6F0FDFA") }
                : new int[]{ Color.parseColor("#F60C1B24"), Color.parseColor("#F4122733") };
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TL_BR, fills);
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setStroke(Math.max(2, dp(ctx, 1)), light ? Color.parseColor("#CCE2E8F0") : Color.parseColor("#55FFFFFF"));
        return gd;
    }

    public static GradientDrawable modalInput(Context ctx, int radiusDp, boolean light) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setColor(light ? Color.parseColor("#F1F5F9") : Color.parseColor("#EB162A36"));
        gd.setStroke(Math.max(1, dp(ctx, 1)), light ? Color.parseColor("#CBD5E1") : Color.parseColor("#44FFFFFF"));
        return gd;
    }

    public static GradientDrawable luminousPill(Context ctx, int radiusDp) {
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{ Color.parseColor("#0F766E"), Color.parseColor("#0D9488"), Color.parseColor("#06B6D4") });
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setStroke(Math.max(2, dp(ctx, 1)), Color.parseColor("#88FFFFFF"));
        return gd;
    }

    public static GradientDrawable solidPill(Context ctx, int radiusDp, int fillColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setColor(fillColor);
        gd.setStroke(Math.max(1, dp(ctx, 1)), Color.parseColor("#55FFFFFF"));
        return gd;
    }

    public static GradientDrawable mutedPill(Context ctx, int radiusDp, boolean light) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setColor(light ? Color.parseColor("#9CFFFFFF") : Color.parseColor("#28FFFFFF"));
        gd.setStroke(Math.max(1, dp(ctx, 1)), light ? Color.parseColor("#DCFFFFFF") : Color.parseColor("#38FFFFFF"));
        return gd;
    }

    public static GradientDrawable amberBento(Context ctx, int radiusDp, boolean light) {
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                light
                        ? new int[]{ Color.parseColor("#D6FEF3C7"), Color.parseColor("#B8FDE68A") }
                        : new int[]{ Color.parseColor("#55F59E0B"), Color.parseColor("#35D97706") });
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setStroke(Math.max(2, dp(ctx, 1)), light ? Color.parseColor("#EEFFFFFF") : Color.parseColor("#66FBBF24"));
        return gd;
    }

    public static GradientDrawable tintBadge(Context ctx, int radiusDp, boolean light, int baseColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setColor(Color.argb(light ? 34 : 58, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor)));
        return gd;
    }

    public static Drawable floatingDockBg(Context ctx, boolean light) {
        float r = dp(ctx, 28);
        int[] fills = light
                ? new int[]{ Color.parseColor("#E6FFFFFF"), Color.parseColor("#C6F0FDFA") }
                : new int[]{ Color.parseColor("#58132B38"), Color.parseColor("#42091720") };
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, fills);
        gd.setCornerRadius(r);
        gd.setStroke(Math.max(2, dp(ctx, 1)), light ? Color.parseColor("#FAFFFFFF") : Color.parseColor("#5CFFFFFF"));
        return gd;
    }

    public static ImageView vectorIcon(Context ctx, int resId, int sizeDp, int tintColor) {
        ImageView iv = new ImageView(ctx);
        iv.setImageResource(resId);
        iv.setColorFilter(tintColor, PorterDuff.Mode.SRC_IN);
        int px = dp(ctx, sizeDp);
        iv.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        return iv;
    }
}

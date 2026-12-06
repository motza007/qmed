package com.pmdeveloper.qmed;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.view.View;

import java.util.Locale;

/**
 * Mint-Aqua Ceramic Aurora Backdrop + Glowing SweepGradient Adherence Ring for QMed.
 */
public final class MedCanvasViews {
    private MedCanvasViews() {}

    public static class AuroraBackdropView extends View {
        private final boolean lightMode;
        private final Paint orbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int lastW = -1;
        private int lastH = -1;
        private Shader[] orbShaders;
        private float[] orbCx, orbCy, orbR;
        private Shader[] sphereShaders;
        private float[] spCx, spCy, spR;

        public AuroraBackdropView(Context ctx, boolean light) {
            super(ctx);
            this.lightMode = light;
            rimPaint.setStyle(Paint.Style.STROKE);
        }

        private void prepareOrbs(int w, int h) {
            if (w <= 0 || h <= 0) return;
            lastW = w;
            lastH = h;
            orbCx = new float[]{ w * 0.16f, w * 0.88f, w * 0.18f, w * 0.84f };
            orbCy = new float[]{ h * 0.12f, h * 0.34f, h * 0.66f, h * 0.88f };
            orbR  = new float[]{ w * 0.84f, w * 0.78f, w * 0.78f, w * 0.82f };
            int[] cols = lightMode
                    ? new int[]{
                    Color.argb(150, 45, 212, 191),  // Luminous Mint Teal
                    Color.argb(135, 56, 189, 248),  // Aqua Sky
                    Color.argb(120, 167, 139, 250), // Soft Lavender
                    Color.argb(130, 110, 231, 183)  // Fresh Seafoam
            }
                    : new int[]{
                    Color.argb(115, 20, 184, 166),  // Neon Teal
                    Color.argb(105, 14, 165, 233),  // Electric Cyan
                    Color.argb(90, 99, 102, 241),   // Deep Indigo
                    Color.argb(85, 16, 185, 129)    // Emerald Glow
            };
            orbShaders = new Shader[4];
            for (int i = 0; i < 4; i++) {
                orbShaders[i] = new RadialGradient(orbCx[i], orbCy[i], orbR[i],
                        new int[]{ cols[i], Color.argb(0, Color.red(cols[i]), Color.green(cols[i]), Color.blue(cols[i])) },
                        new float[]{ 0f, 1f }, Shader.TileMode.CLAMP);
            }
            spCx = new float[]{ w * 0.88f, w * 0.10f, w * 0.78f };
            spCy = new float[]{ h * 0.22f, h * 0.58f, h * 0.78f };
            spR  = new float[]{ w * 0.16f, w * 0.13f, w * 0.20f };
            sphereShaders = new Shader[3];
            for (int i = 0; i < 3; i++) {
                float r = spR[i];
                int hi = lightMode ? Color.argb(105, 255, 255, 255) : Color.argb(52, 165, 243, 252);
                int mid = lightMode ? Color.argb(30, 13, 148, 136) : Color.argb(24, 20, 184, 166);
                int edge = lightMode ? Color.argb(10, 255, 255, 255) : Color.argb(6, 45, 212, 191);
                sphereShaders[i] = new RadialGradient(
                        spCx[i] - r * 0.34f, spCy[i] - r * 0.34f, r * 1.15f,
                        new int[]{ hi, mid, edge },
                        new float[]{ 0f, 0.58f, 1f }, Shader.TileMode.CLAMP);
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            canvas.drawColor(MedTheme.bg(lightMode));
            if (w != lastW || h != lastH || orbShaders == null) {
                prepareOrbs(w, h);
            }
            if (orbShaders != null) {
                for (int i = 0; i < 4; i++) {
                    orbPaint.setShader(orbShaders[i]);
                    canvas.drawCircle(orbCx[i], orbCy[i], orbR[i], orbPaint);
                }
            }
            if (sphereShaders != null) {
                rimPaint.setStrokeWidth(Math.max(1.5f, getResources().getDisplayMetrics().density));
                rimPaint.setColor(lightMode ? Color.argb(95, 255, 255, 255) : Color.argb(36, 255, 255, 255));
                for (int i = 0; i < 3; i++) {
                    orbPaint.setShader(sphereShaders[i]);
                    canvas.drawCircle(spCx[i], spCy[i], spR[i], orbPaint);
                    canvas.drawCircle(spCx[i], spCy[i], spR[i], rimPaint);
                }
            }
            orbPaint.setShader(null);
        }
    }

    public static class AdherenceRingView extends View {
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pctPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF oval = new RectF();

        private float ratio = 0f;
        private String subLabel = "ADHERENCE";

        public AdherenceRingView(Context ctx) {
            super(ctx);
            float d = ctx.getResources().getDisplayMetrics().density;
            trackPaint.setStyle(Paint.Style.STROKE);
            trackPaint.setStrokeWidth(9f * d);
            trackPaint.setStrokeCap(Paint.Cap.ROUND);

            glowPaint.setStyle(Paint.Style.STROKE);
            glowPaint.setStrokeWidth(16f * d);
            glowPaint.setStrokeCap(Paint.Cap.ROUND);

            arcPaint.setStyle(Paint.Style.STROKE);
            arcPaint.setStrokeWidth(9f * d);
            arcPaint.setStrokeCap(Paint.Cap.ROUND);

            pctPaint.setTextAlign(Paint.Align.CENTER);
            pctPaint.setTypeface(Typeface.DEFAULT_BOLD);
            pctPaint.setTextSize(19f * d);

            subPaint.setTextAlign(Paint.Align.CENTER);
            subPaint.setTextSize(10f * d);
        }

        public void setState(float ratioVal, String label, int accentColor, int trackColor, int textColor) {
            this.ratio = Math.max(0f, Math.min(1f, ratioVal));
            this.subLabel = label != null ? label : "ADHERENCE";
            trackPaint.setColor(trackColor);
            glowPaint.setColor(Color.argb(62, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)));
            arcPaint.setColor(accentColor);
            pctPaint.setColor(textColor);
            subPaint.setColor(textColor);
            subPaint.setAlpha(190);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float d = getResources().getDisplayMetrics().density;
            float pad = 11f * d;
            float size = Math.min(getWidth(), getHeight());
            float left = (getWidth() - size) / 2f + pad;
            float top = (getHeight() - size) / 2f + pad;
            oval.set(left, top, left + size - 2f * pad, top + size - 2f * pad);

            canvas.drawArc(oval, 0f, 360f, false, trackPaint);
            float sweep = Math.max(ratio > 0f ? 10f : 0f, 360f * ratio);
            if (sweep > 0f) {
                float cx = oval.centerX(), cy = oval.centerY();
                arcPaint.setShader(new SweepGradient(cx, cy,
                        new int[]{ Color.parseColor("#0D9488"), Color.parseColor("#06B6D4"), Color.parseColor("#2DD4BF"), Color.parseColor("#0D9488") },
                        null));
                canvas.drawArc(oval, -90f, sweep, false, glowPaint);
                canvas.drawArc(oval, -90f, sweep, false, arcPaint);
                arcPaint.setShader(null);
            }
            int pct = Math.round(ratio * 100f);
            float cy = oval.centerY();
            canvas.drawText(String.format(Locale.US, "%d%%", pct), oval.centerX(), cy + 3f * d, pctPaint);
            canvas.drawText(subLabel, oval.centerX(), cy + 17f * d, subPaint);
        }
    }
}

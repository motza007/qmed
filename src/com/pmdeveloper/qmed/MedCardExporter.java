package com.pmdeveloper.qmed;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.TextPaint;

import java.io.File;
import java.io.FileOutputStream;
import java.util.List;
import java.util.Set;

/**
 * Generates a crisp 1080x1350 Caregiver Medication Schedule PNG card ready for LINE family groups.
 */
public final class MedCardExporter {
    private MedCardExporter() {}

    public static File exportSchedulePng(Context ctx, List<MedModels.MedItem> meds, Set<String> takenToday) throws Exception {
        int W = 1080;
        int H = 1350;
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bgPaint.setShader(new LinearGradient(0, 0, W, H,
                Color.parseColor("#0F766E"), Color.parseColor("#0284C7"), Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, bgPaint);

        Paint cardPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        cardPaint.setColor(Color.parseColor("#F5FFFFFF"));
        c.drawRoundRect(new RectF(56, 72, W - 56, H - 72), 42, 42, cardPaint);

        TextPaint titleP = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        titleP.setColor(Color.parseColor("#0F172A"));
        titleP.setTypeface(Typeface.DEFAULT_BOLD);
        titleP.setTextSize(48f);
        c.drawText(AppLang.t(ctx, "Today's Doses"), 104, 168, titleP);

        TextPaint subP = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        subP.setColor(Color.parseColor("#0D9488"));
        subP.setTypeface(Typeface.DEFAULT_BOLD);
        subP.setTextSize(28f);
        c.drawText("QMed · " + MedRepository.todayKey(), 104, 214, subP);

        Paint pillBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        TextPaint nameP = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        nameP.setColor(Color.parseColor("#0F172A"));
        nameP.setTypeface(Typeface.DEFAULT_BOLD);
        nameP.setTextSize(32f);

        TextPaint doseP = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        doseP.setColor(Color.parseColor("#475569"));
        doseP.setTextSize(25f);

        float y = 268f;
        int maxRows = Math.min(6, meds.size());
        for (int i = 0; i < maxRows; i++) {
            MedModels.MedItem m = meds.get(i);
            pillBg.setColor(Color.parseColor("#F1F5F9"));
            c.drawRoundRect(new RectF(96, y, W - 96, y + 144), 24, 24, pillBg);

            String nm = m.name.length() > 34 ? m.name.substring(0, 33) + "…" : m.name;
            c.drawText(nm, 128, y + 52, nameP);

            String slotsText = joinSlotLabels(ctx, m.slots);
            String line2 = m.dosage + " · " + AppLang.t(ctx, mealLabelKey(m.mealTiming)) + " · " + slotsText;
            if (line2.length() > 54) line2 = line2.substring(0, 53) + "…";
            c.drawText(line2, 128, y + 98, doseP);
            y += 162f;
        }

        TextPaint footP = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        footP.setColor(Color.parseColor("#64748B"));
        footP.setTextSize(22f);
        c.drawText(AppLang.t(ctx, "Medical Note: Verify dosage with your pharmacist or doctor."), 104, H - 108, footP);

        File out = new File(MedShareProvider.getSharedDir(ctx), "QMed_Schedule_" + System.currentTimeMillis() + ".png");
        try (FileOutputStream fos = new FileOutputStream(out)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 95, fos);
            fos.flush();
        }
        bmp.recycle();
        return out;
    }

    public static String mealLabelKey(String mealTiming) {
        if (MedModels.MEAL_BEFORE.equals(mealTiming)) return "Before Meal";
        if (MedModels.MEAL_WITH.equals(mealTiming)) return "With Meal";
        if (MedModels.MEAL_ANY.equals(mealTiming)) return "Any Time";
        return "After Meal";
    }

    public static String slotLabelKey(String slot) {
        if (MedModels.SLOT_MORNING.equals(slot)) return "Morning";
        if (MedModels.SLOT_NOON.equals(slot)) return "Noon";
        if (MedModels.SLOT_EVENING.equals(slot)) return "Evening";
        if (MedModels.SLOT_BEDTIME.equals(slot)) return "Bedtime";
        return "Morning";
    }

    public static String joinSlotLabels(Context ctx, List<String> slots) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < slots.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(AppLang.t(ctx, slotLabelKey(slots.get(i))));
        }
        return sb.toString();
    }
}

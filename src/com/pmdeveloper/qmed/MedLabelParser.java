package com.pmdeveloper.qmed;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java offline parser for Thai & English pharmacy bag / bottle labels.
 * Strips raw JSON, HTML comments, and Markdown symbols cleanly (KAIZEN-016).
 */
public final class MedLabelParser {
    private static final Pattern BBOX_PATTERN = Pattern.compile("<!--\\s*BBOX:[^>]*-->");
    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("<[^>]+>");
    private static final Pattern MD_PREFIX_PATTERN = Pattern.compile("^(#+|\\*|\\-|•)\\s*");
    private static final Pattern DOSE_TH_PATTERN = Pattern.compile("ครั้งละ\\s*([0-9]+(?:\\.[0-9]+)?|ครึ่ง)\\s*(เม็ด|แคปซูล|ช้อนชา|ช้อนโต๊ะ|ซอง|มิลลิลิตร|มล\\.?|หยด)");
    private static final Pattern DOSE_EN_PATTERN = Pattern.compile("(?i)(?:take|use|give)\\s+([0-9]+(?:\\.[0-9]+)?|one|two|half)\\s+(tablet|tablets|tab|tabs|capsule|capsules|cap|caps|ml|tsp|drop|drops)");
    private static final Pattern EVERY_HRS_PATTERN = Pattern.compile("ทุก\\s*([0-9]+)\\s*(?:ชั่วโมง|ชม\\.?)|(?i)every\\s+([0-9]+)\\s*(?:hr|hrs|hour|hours)");

    private MedLabelParser() {}

    public static MedModels.MedItem parse(String ocrText, String nlpJson) {
        String cleanText = sanitizeRawText(ocrText);
        List<String> lines = splitLines(cleanText);

        String name = extractMedicineName(lines, nlpJson);
        String dosage = extractDosage(cleanText);
        String mealTiming = extractMealTiming(cleanText);
        List<String> slots = extractSlots(cleanText, dosage);
        String warning = extractWarning(lines, name);

        return new MedModels.MedItem(
                "med_" + System.currentTimeMillis(),
                name,
                dosage,
                mealTiming,
                slots,
                warning,
                "",
                System.currentTimeMillis()
        );
    }

    public static String sanitizeRawText(String raw) {
        if (raw == null) return "";
        String s = BBOX_PATTERN.matcher(raw).replaceAll(" ");
        s = HTML_TAG_PATTERN.matcher(s).replaceAll(" ");
        s = s.replace("**", "").replace("__", "").replace("`", "");
        return s.trim();
    }

    private static List<String> splitLines(String text) {
        List<String> out = new ArrayList<>();
        for (String raw : text.split("\\r?\\n")) {
            String c = MD_PREFIX_PATTERN.matcher(raw.trim()).replaceFirst("").trim();
            if (!c.isEmpty() && !c.startsWith("{") && !c.startsWith("}")) {
                out.add(c);
            }
        }
        return out;
    }

    private static String extractMedicineName(List<String> lines, String nlpJson) {
        for (String ln : lines) {
            if (ln.contains("ชื่อยา")) {
                String val = ln.replaceFirst("^.*ชื่อยา\\s*[:\\-]?\\s*", "").trim();
                if (val.length() >= 2) return limitLen(val, 64);
            }
            if (ln.toLowerCase(Locale.US).startsWith("drug:") || ln.toLowerCase(Locale.US).startsWith("medication:")) {
                String val = ln.replaceFirst("(?i)^(?:drug|medication)\\s*[:\\-]?\\s*", "").trim();
                if (val.length() >= 2) return limitLen(val, 64);
            }
        }
        for (String ln : lines) {
            String low = ln.toLowerCase(Locale.US);
            if (low.contains("โรงพยาบาล") || low.contains("คลินิก") || low.contains("pharmacy")
                    || low.contains("hospital") || low.contains("วันที่") || low.contains("hn:")
                    || low.contains("ชื่อผู้ป่วย") || low.contains("patient") || ln.startsWith("โทร")) {
                continue;
            }
            if (ln.matches(".*(mg|มก\\.|mcg|ml|Paracetamol|Amoxicillin|Ibuprofen|Cetirizine|Omeprazole|Metformin|ยา).*")
                    && ln.length() >= 3) {
                return limitLen(ln, 64);
            }
        }
        if (nlpJson != null && nlpJson.trim().startsWith("{")) {
            try {
                JSONObject obj = new JSONObject(nlpJson);
                String t = obj.optString("title", "").trim();
                if (!t.isEmpty() && !t.contains("{")) return limitLen(t, 64);
            } catch (Throwable ignored) {}
        }
        for (String ln : lines) {
            if (ln.length() >= 3) return limitLen(ln, 64);
        }
        return "Scanned Medicine";
    }

    private static String extractDosage(String text) {
        Matcher mTh = DOSE_TH_PATTERN.matcher(text);
        if (mTh.find()) {
            return "ครั้งละ " + mTh.group(1) + " " + mTh.group(2);
        }
        Matcher mEn = DOSE_EN_PATTERN.matcher(text);
        if (mEn.find()) {
            return "Take " + mEn.group(1) + " " + mEn.group(2);
        }
        Matcher mHr = EVERY_HRS_PATTERN.matcher(text);
        if (mHr.find()) {
            String hr = mHr.group(1) != null ? mHr.group(1) : mHr.group(2);
            return "Every " + hr + " hrs";
        }
        return "1 tablet";
    }

    private static String extractMealTiming(String text) {
        String low = text.toLowerCase(Locale.US);
        if (text.contains("ก่อนอาหาร") || low.contains("before meal") || low.contains("empty stomach")) {
            return MedModels.MEAL_BEFORE;
        }
        if (text.contains("หลังอาหารทันที") || text.contains("พร้อมอาหาร") || low.contains("with meal") || low.contains("with food")) {
            return MedModels.MEAL_WITH;
        }
        if (text.contains("หลังอาหาร") || low.contains("after meal")) {
            return MedModels.MEAL_AFTER;
        }
        if (text.contains("เมื่อมีอาการ") || low.contains("as needed") || low.contains("prn")) {
            return MedModels.MEAL_ANY;
        }
        return MedModels.MEAL_AFTER;
    }

    private static List<String> extractSlots(String text, String dosage) {
        Set<String> set = new LinkedHashSet<>();
        String low = text.toLowerCase(Locale.US);
        if (text.contains("เช้า") || low.contains("morning")) set.add(MedModels.SLOT_MORNING);
        if (text.contains("กลางวัน") || text.contains("เที่ยง") || low.contains("noon") || low.contains("lunch")) set.add(MedModels.SLOT_NOON);
        if (text.contains("เย็น") || low.contains("evening") || low.contains("dinner")) set.add(MedModels.SLOT_EVENING);
        if (text.contains("ก่อนนอน") || low.contains("bedtime") || low.contains("night")) set.add(MedModels.SLOT_BEDTIME);

        if (set.isEmpty()) {
            if (low.contains("once daily") || text.contains("วันละ 1 ครั้ง")) {
                set.add(MedModels.SLOT_MORNING);
            } else if (low.contains("twice") || text.contains("วันละ 2 ครั้ง") || low.contains("bid")) {
                set.add(MedModels.SLOT_MORNING);
                set.add(MedModels.SLOT_EVENING);
            } else if (low.contains("three times") || text.contains("วันละ 3 ครั้ง") || low.contains("tid")) {
                set.add(MedModels.SLOT_MORNING);
                set.add(MedModels.SLOT_NOON);
                set.add(MedModels.SLOT_EVENING);
            } else if (text.contains("ทุก 4") || text.contains("ทุก 6") || low.contains("every 4") || low.contains("every 6") || low.contains("qid")) {
                set.add(MedModels.SLOT_MORNING);
                set.add(MedModels.SLOT_NOON);
                set.add(MedModels.SLOT_EVENING);
                set.add(MedModels.SLOT_BEDTIME);
            } else {
                set.add(MedModels.SLOT_MORNING);
                set.add(MedModels.SLOT_EVENING);
            }
        }
        return new ArrayList<>(set);
    }

    private static String extractWarning(List<String> lines, String pickedName) {
        List<String> notes = new ArrayList<>();
        for (String ln : lines) {
            if (ln.equals(pickedName)) continue;
            String low = ln.toLowerCase(Locale.US);
            if (ln.contains("คำเตือน") || ln.contains("ง่วง") || ln.contains("ห้าม")
                    || ln.contains("อาการ") || ln.contains("ติดต่อกัน") || ln.contains("สรรพคุณ")
                    || low.contains("warning") || low.contains("drowsy") || low.contains("caution")
                    || low.contains("finish") || low.contains("symptom")) {
                notes.add(ln);
            }
        }
        if (notes.isEmpty()) {
            return "Check original bag label before taking";
        }
        String joined = String.join(" · ", notes);
        return limitLen(joined, 120);
    }

    private static String limitLen(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}

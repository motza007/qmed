package com.pmdeveloper.qmed;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Local JSON persistence for QMed medication records and daily dose completion logs.
 */
public final class MedRepository {
    private static final String FILE_MEDS = "qmed_items.json";
    private static final String FILE_LOGS = "qmed_daily_taken.json";

    private MedRepository() {}

    public static String todayKey() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    public static synchronized List<MedModels.MedItem> list(Context ctx) {
        List<MedModels.MedItem> out = new ArrayList<>();
        try {
            File f = new File(ctx.getFilesDir(), FILE_MEDS);
            if (!f.exists()) return out;
            String raw = readFile(f);
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                List<String> slots = new ArrayList<>();
                JSONArray sa = o.optJSONArray("slots");
                if (sa != null) {
                    for (int j = 0; j < sa.length(); j++) slots.add(sa.optString(j));
                }
                out.add(new MedModels.MedItem(
                        o.optString("id"),
                        o.optString("name"),
                        o.optString("dosage", "1 tablet"),
                        o.optString("mealTiming", MedModels.MEAL_AFTER),
                        slots,
                        o.optString("warningNote", ""),
                        o.optString("imagePath", ""),
                        o.optLong("createdAt", 0L)
                ));
            }
        } catch (Throwable ignored) {}
        return out;
    }

    public static synchronized void saveAll(Context ctx, List<MedModels.MedItem> items) {
        try {
            JSONArray arr = new JSONArray();
            for (MedModels.MedItem m : items) {
                JSONObject o = new JSONObject();
                o.put("id", m.id);
                o.put("name", m.name);
                o.put("dosage", m.dosage);
                o.put("mealTiming", m.mealTiming);
                JSONArray sa = new JSONArray();
                for (String s : m.slots) sa.put(s);
                o.put("slots", sa);
                o.put("warningNote", m.warningNote);
                o.put("imagePath", m.imagePath);
                o.put("createdAt", m.createdAt);
                arr.put(o);
            }
            writeFile(new File(ctx.getFilesDir(), FILE_MEDS), arr.toString());
        } catch (Throwable ignored) {}
    }

    public static synchronized void upsert(Context ctx, MedModels.MedItem item) {
        List<MedModels.MedItem> items = list(ctx);
        boolean found = false;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).id.equals(item.id)) {
                items.set(i, item);
                found = true;
                break;
            }
        }
        if (!found) items.add(0, item);
        saveAll(ctx, items);
    }

    public static synchronized void delete(Context ctx, String medId) {
        List<MedModels.MedItem> items = list(ctx);
        for (int i = items.size() - 1; i >= 0; i--) {
            if (items.get(i).id.equals(medId)) {
                String img = items.get(i).imagePath;
                if (img != null && !img.isEmpty()) {
                    try { new File(img).delete(); } catch (Throwable ignored) {}
                }
                items.remove(i);
            }
        }
        saveAll(ctx, items);
    }

    public static synchronized Set<String> getTakenKeysToday(Context ctx) {
        Set<String> set = new HashSet<>();
        try {
            File f = new File(ctx.getFilesDir(), FILE_LOGS);
            if (!f.exists()) return set;
            JSONObject obj = new JSONObject(readFile(f));
            if (!todayKey().equals(obj.optString("date"))) return set;
            JSONArray arr = obj.optJSONArray("keys");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) set.add(arr.optString(i));
            }
        } catch (Throwable ignored) {}
        return set;
    }

    public static synchronized boolean isTakenToday(Context ctx, String medId, String slot) {
        return getTakenKeysToday(ctx).contains(medId + "|" + slot);
    }

    public static synchronized void toggleTakenToday(Context ctx, String medId, String slot) {
        Set<String> set = getTakenKeysToday(ctx);
        String k = medId + "|" + slot;
        if (set.contains(k)) set.remove(k);
        else set.add(k);
        try {
            JSONObject obj = new JSONObject();
            obj.put("date", todayKey());
            JSONArray arr = new JSONArray();
            for (String s : set) arr.put(s);
            obj.put("keys", arr);
            writeFile(new File(ctx.getFilesDir(), FILE_LOGS), obj.toString());
        } catch (Throwable ignored) {}
    }

    private static String readFile(File f) throws Exception {
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] buf = new byte[(int) f.length()];
            int read = 0;
            while (read < buf.length) {
                int r = fis.read(buf, read, buf.length - read);
                if (r < 0) break;
                read += r;
            }
            return new String(buf, 0, read, StandardCharsets.UTF_8);
        }
    }

    private static void writeFile(File f, String content) throws Exception {
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
            fos.flush();
        }
    }
}

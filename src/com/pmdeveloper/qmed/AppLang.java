package com.pmdeveloper.qmed;

import android.content.Context;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 1-tap EN/TH localization dictionary for QMed Offline Rx Scanner & Pill Reminder.
 */
public final class AppLang {
    private static final String PREFS = "qmed_lang_prefs";
    private static final String KEY_LANG = "app_lang";
    public static final String EN = "en";
    public static final String TH = "th";

    private static volatile String cachedLang = null;
    private static final Map<String, String> EN_TO_TH;

    static {
        Map<String, String> m = new HashMap<>();
        m.put("Free %d/5 today", "ฟรีวันนี้ %d/5");
        m.put("Pro Active", "Pro พร้อมใช้งาน");
        m.put("Schedule", "ตารางยา");
        m.put("Scan Rx", "สแกนซองยา");
        m.put("Cabinet", "คลังยา");
        m.put("Today's Doses", "ตารางกินยาวันนี้");
        m.put("ADHERENCE", "วินัยกินยา");
        m.put("%d / %d taken today", "กินแล้ว %d / %d มื้อวันนี้");
        m.put("Next Dose: %s", "มื้อถัดไป: %s");
        m.put("All caught up today!", "ครบทุกมื้อของวันนี้แล้ว!");
        m.put("Share LINE", "แชร์ LINE");
        m.put("Reminders", "เตือนกินยา");

        m.put("All", "ทั้งหมด");
        m.put("Morning", "เช้า");
        m.put("Noon", "กลางวัน");
        m.put("Evening", "เย็น");
        m.put("Bedtime", "ก่อนนอน");
        m.put("Before Meal", "ก่อนอาหาร");
        m.put("After Meal", "หลังอาหาร");
        m.put("With Meal", "พร้อมอาหาร");
        m.put("Any Time", "เมื่อมีอาการ");

        m.put("Reading pharmacy label...", "กำลังอ่านฉลากยาด้วย AI ออฟไลน์...");
        m.put("No medicines in this slot — tap + Scan Rx below", "ยังไม่มีรายการยาในช่วงนี้ — แตะ + สแกนซองยา ด้านล่างได้เลย");
        m.put("No saved medicines yet", "ยังไม่มีรายการยาในคลัง");
        m.put("Search medicine name or warning...", "ค้นหาชื่อยา อาการ หรือคำเตือน...");
        m.put("Take", "กินเลย");
        m.put("Taken", "กินแล้ว");
        m.put("Reminders Active", "ตั้งเตือนแล้ว");
        m.put("Daily Slots", "ช่วงเวลากินยา");

        m.put("Scan Prescription / Pill Bag", "สแกนซองยา / ฉลากยา");
        m.put("Take Label Photo", "ถ่ายรูปซองยา");
        m.put("Select Label Photo", "เลือกรูปซองยาในเครื่อง");
        m.put("Add Medicine Manually", "เพิ่มรายการยาเอง");

        m.put("Review & Save Medicine", "ตรวจสอบและบันทึกรายการยา");
        m.put("Medicine Name", "ชื่อยา");
        m.put("Dosage (e.g., 1 tablet)", "ขนาดรับประทาน (เช่น ครั้งละ 1 เม็ด)");
        m.put("Meal Timing", "เวลากับมื้ออาหาร");
        m.put("Time Slots", "ช่วงเวลาที่ต้องกิน");
        m.put("Warning / Usage Note", "คำเตือน / สรรพคุณ");
        m.put("Save Medicine", "บันทึกรายการยา");
        m.put("Medicine saved", "บันทึกรายการยาเรียบร้อยแล้ว");
        m.put("Edit", "แก้ไข");
        m.put("Delete", "ลบ");
        m.put("Close", "ปิด");
        m.put("Cancel", "ยกเลิก");
        m.put("Tap photo to zoom", "แตะรูปเพื่อขยายเต็มจอ");
        m.put("Zoom 100%", "ซูม 100%");
        m.put("Fit Screen", "พอดีหน้าจอ");
        m.put("Attached Label Photo", "รูปซองยาต้นฉบับที่แนบ");

        m.put("More & Settings", "เมนูเพิ่มเติม & ตั้งค่า");
        m.put("Switch to Deep Aqua Dark", "สลับเป็นธีม Deep Aqua Dark");
        m.put("Switch to Ceramic Mint Glass", "สลับเป็นธีม Ceramic Mint Glass");
        m.put("Language: English -> ไทย", "Language: English -> ไทย");
        m.put("ภาษา: ไทย -> English", "ภาษา: ไทย -> English");
        m.put("Unlock QMed Pro (%s Lifetime)", "ปลดล็อก QMed Pro (%s ตลอดชีพ)");
        m.put("QMed Pro Active (Unlimited)", "QMed Pro ใช้งานอยู่ (ไม่จำกัด)");
        m.put("Restore Purchase", "กู้คืนสิทธิ์การซื้อ (Restore Purchase)");
        m.put("Offline Rx AI Engine", "ระบบ AI อ่านฉลากยาออฟไลน์");
        m.put("Thai/EN Rx AI Ready 100%", "AI อ่านซองยาไทย/อังกฤษ พร้อมใช้งาน 100%");
        m.put("Preparing offline Thai/EN Rx AI...", "กำลังเตรียมระบบ AI อ่านซองยา...");
        m.put("Failed to load AI model: %s", "โหลดโมเดล AI ไม่สำเร็จ: %s");
        m.put("Prescriptions & pill schedules stay 100% on your phone. Zero cloud uploads.", "รูปซองยาและตารางกินยาทั้งหมดเก็บในเครื่อง 100% ไม่มีการอัปโหลดขึ้นคลาวด์");
        m.put("Unlock QMed Pro (%s · One-Time)", "ปลดล็อก QMed Pro (%s · จ่ายครั้งเดียว)");
        m.put("Care for your whole family offline — unlimited Rx label scans, caregiver PNG cards & smart slot reminders.", "ดูแลคนที่คุณรักแบบออฟไลน์เต็มรูปแบบ — สแกนซองยาไม่จำกัด แชร์ตารางยาเข้า LINE และแจ้งเตือนครบทุกมื้อ");
        m.put("Unlimited Thai & English pill bag OCR scans", "สแกนฉลากยาไทย/อังกฤษได้ไม่จำกัดจำนวนครั้ง");
        m.put("1-tap Caregiver Schedule Card PNG for LINE family groups", "ส่งออกการ์ดตารางยา PNG สวยอ่านง่าย ส่งให้พ่อแม่/ผู้ดูแลใน LINE");
        m.put("Ad-free forever — 100% private health records on device", "เก็บข้อมูลสุขภาพบนเครื่อง 100% ไร้โฆษณาถาวร");
        m.put("Buy Lifetime Pro (%s)", "ซื้อสิทธิ์ Pro ตลอดชีพ (%s)");

        m.put("Checking Play Store...", "กำลังตรวจสอบ Play Store...");
        m.put("Play Store unavailable offline — check connection to buy or restore", "ไม่สามารถเชื่อมต่อ Play Store ได้ — กรุณาเช็กอินเทอร์เน็ตเพื่อซื้อหรือกู้คืนสิทธิ์");
        m.put("Pro license restored!", "กู้คืนสิทธิ์ Pro เรียบร้อยแล้ว!");
        m.put("Pro unlocked!", "ปลดล็อกสิทธิ์ Pro เรียบร้อยแล้ว!");
        m.put("Watch Ad for +2 Free Credits", "ดูโฆษณาสั้น รับเพิ่ม +2 ครั้งฟรี");
        m.put("Earned +2 free credits!", "รับสิทธิ์เพิ่มฟรี +2 ครั้งแล้ว!");
        m.put("Ad loading... please try again in a moment", "กำลังโหลดโฆษณา กรุณาลองอีกครั้งสักครู่");
        m.put("No previous purchase found for this Google account", "ไม่พบประวัติการสั่งซื้อในบัญชี Google นี้");
        m.put("Camera permission is required to scan pill labels", "ต้องอนุญาตใช้กล้องเพื่อถ่ายรูปซองยา");
        m.put("Daily free limit (5/5) reached — Unlock Pro for unlimited scans", "ใช้สิทธิ์สแกนฟรีครบ 5 ครั้งวันนี้แล้ว — ปลดล็อก Pro เพื่อสแกนไม่จำกัด");
        m.put("Export failed: %s", "ส่งออกไม่สำเร็จ: %s");
        m.put("Reminders scheduled: 08:00, 12:00, 18:00, 21:00", "ตั้งเวลาแจ้งเตือนแล้ว: 08:00, 12:00, 18:00, 21:00");
        m.put("Reminders paused", "ปิดการแจ้งเตือนชั่วคราวแล้ว");
        m.put("Medical Note: Verify dosage with your pharmacist or doctor.", "คำแนะนำ: โปรดตรวจสอบขนาดยาเทียบกับฉลากยาจริงหรือปรึกษาเภสัชกรเสมอ");
        EN_TO_TH = Collections.unmodifiableMap(m);
    }

    private AppLang() {}

    public static String get(Context ctx) {
        if (cachedLang != null) return cachedLang;
        if (ctx != null) {
            String saved = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LANG, null);
            if (EN.equals(saved) || TH.equals(saved)) {
                cachedLang = saved;
                return cachedLang;
            }
        }
        String sys = Locale.getDefault().getLanguage();
        cachedLang = "th".equalsIgnoreCase(sys) ? TH : EN;
        return cachedLang;
    }

    public static boolean isThai(Context ctx) { return TH.equals(get(ctx)); }

    public static void toggle(Context ctx) {
        String next = isThai(ctx) ? EN : TH;
        cachedLang = next;
        if (ctx != null) {
            ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit().putString(KEY_LANG, next).apply();
        }
    }

    public static String t(Context ctx, String en) {
        if (en == null) return "";
        if (!isThai(ctx)) return en;
        String mapped = EN_TO_TH.get(en);
        return mapped != null ? mapped : en;
    }

    public static String tf(Context ctx, String enFmt, Object... args) {
        return String.format(isThai(ctx) ? Locale.forLanguageTag("th-TH") : Locale.US, t(ctx, enFmt), args);
    }
}

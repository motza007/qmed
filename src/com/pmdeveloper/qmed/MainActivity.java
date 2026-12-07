package com.pmdeveloper.qmed;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.qtensor.ocr.QTensorOcrNative;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * QMed MainActivity — Mint-Aqua Dimensional 3D Liquid Glass UI, Pill Timeline Cards,
 * Adherence Ring, Offline OpenThai OCR+NLP Rx Bag Parsing, Local Slot Reminders & LINE Card Export.
 */
public class MainActivity extends Activity implements ProEntitlementManager.Listener {
    private static final String PREFS = "qmed_ui_prefs";
    private static final String KEY_LIGHT = "theme_light";
    private static final int REQ_PICK_IMAGE = 601;
    private static final int REQ_CAMERA = 602;
    private static final int REQ_CAMERA_PERM = 603;
    private static final int REQ_NOTIF_PERM = 604;

    private static final int PAGE_SCHEDULE = 0;
    private static final int PAGE_CABINET = 1;

    private static final String[] SLOTS = {
            MedModels.SLOT_MORNING, MedModels.SLOT_NOON, MedModels.SLOT_EVENING, MedModels.SLOT_BEDTIME
    };
    private static final String[] MEALS = {
            MedModels.MEAL_BEFORE, MedModels.MEAL_AFTER, MedModels.MEAL_WITH, MedModels.MEAL_ANY
    };

    private enum EngineState { LOADING, READY, ERROR }

    private boolean lightTheme = true;
    private int currentPage = PAGE_SCHEDULE;
    private String selectedSlot = "ALL";
    private String searchQuery = "";
    private boolean scanning = false;
    private boolean nlpReady = false;
    private EngineState engineState = EngineState.LOADING;
    private String engineError = "";

    private long nativeHandle = 0L;
    private QMedModelManager modelManager;
    private ProEntitlementManager proManager;
    private AdMobRewardedManager adMobManager;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private Uri pendingCameraUri;

    private LinearLayout cabinetListHost;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        lightTheme = getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(KEY_LIGHT, true);
        modelManager = new QMedModelManager(this);
        proManager = new ProEntitlementManager(this, this);
        if (!ProEntitlementManager.isPro(this)) {
            adMobManager = new AdMobRewardedManager(this);
        }

        applySystemBars();
        rebuildUi();
        initEngineAsync();
        handleIncomingIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleIncomingIntent(intent);
    }

    private void handleIncomingIntent(Intent intent) {
        if (intent != null && Intent.ACTION_SEND.equals(intent.getAction())) {
            Uri uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (uri != null) processLabelUri(uri);
        }
    }

    private void initEngineAsync() {
        executor.execute(() -> {
            try {
                ensureEngineLoaded();
            } catch (Throwable t) {
                engineState = EngineState.ERROR;
                engineError = t.getMessage() != null ? t.getMessage() : "init error";
                runOnUiThread(this::rebuildUi);
            }
        });
    }

    private synchronized void ensureEngineLoaded() throws Exception {
        if (nativeHandle != 0L && engineState == EngineState.READY) return;
        File textModel = modelManager.ensureTextModel();
        File nlpModel = modelManager.ensureNlpModel();
        long handle = QTensorOcrNative.nativeCreate(4);
        if (handle == 0L) throw new IllegalStateException("Failed to initialize AI engine");
        int tRc = QTensorOcrNative.nativeLoadText(handle, textModel.getAbsolutePath());
        QTensorOcrNative.nativeSetQualityMode(handle, false);
        int nRc = QTensorOcrNative.nativeLoadNlp(handle, nlpModel.getAbsolutePath());
        Log.i("QMedAI", "nativeLoadText rc=" + tRc + " nativeLoadNlp rc=" + nRc);
        if (tRc != 0) throw new IllegalStateException("OCR model rc=" + tRc);
        nativeHandle = handle;
        nlpReady = (nRc == 0);
        engineState = EngineState.READY;
        runOnUiThread(this::rebuildUi);
    }

    @Override
    protected void onDestroy() {
        if (proManager != null) proManager.destroy();
        if (nativeHandle != 0L) {
            try { QTensorOcrNative.nativeDestroy(nativeHandle); } catch (Throwable ignored) {}
            nativeHandle = 0L;
        }
        executor.shutdownNow();
        super.onDestroy();
    }

    @Override public void onProStateChanged(boolean isPro) { runOnUiThread(this::rebuildUi); }
    @Override public void onBillingMessage(String msg) { runOnUiThread(() -> Toast.makeText(this, msg, Toast.LENGTH_LONG).show()); }

    private String t(String key) { return AppLang.t(this, key); }
    private String tf(String key, Object... args) { return AppLang.tf(this, key, args); }
    private int dp(int v) { return MedTheme.dp(this, v); }

    private void applySystemBars() {
        Window w = getWindow();
        if (w == null) return;
        int col = MedTheme.bg(lightTheme);
        w.setStatusBarColor(col);
        w.setNavigationBarColor(col);
        if (Build.VERSION.SDK_INT >= 23) {
            int flags = w.getDecorView().getSystemUiVisibility();
            if (lightTheme) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            w.getDecorView().setSystemUiVisibility(flags);
        }
    }

    private void rebuildUi() {
        applySystemBars();
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(MedTheme.bg(lightTheme));
        root.setFitsSystemWindows(true);
        root.setClipChildren(false);
        root.addView(new MedCanvasViews.AuroraBackdropView(this, lightTheme),
                new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setClipChildren(false);
        shell.setClipToPadding(false);
        shell.setPadding(dp(16), dp(10), dp(16), dp(8));

        shell.addView(buildTopHeader());
        shell.addView(spaceV(10));

        if (scanning) {
            LinearLayout banner = new LinearLayout(this);
            banner.setOrientation(LinearLayout.HORIZONTAL);
            banner.setGravity(Gravity.CENTER_VERTICAL);
            banner.setBackground(MedTheme.amberBento(this, 16, lightTheme));
            banner.setElevation(dp(8));
            banner.setPadding(dp(14), dp(10), dp(14), dp(10));
            banner.addView(MedTheme.vectorIcon(this, R.drawable.ic_pill, 18, MedTheme.amberTxt(lightTheme)));
            banner.addView(spaceH(8));
            TextView st = new TextView(this);
            st.setText(t("Reading pharmacy label..."));
            st.setTextSize(13f);
            st.setTypeface(Typeface.DEFAULT_BOLD);
            st.setTextColor(MedTheme.amberTxt(lightTheme));
            banner.addView(st);
            shell.addView(banner);
            shell.addView(spaceV(10));
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipChildren(false);
        scroll.setClipToPadding(false);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setClipChildren(false);
        body.setClipToPadding(false);
        body.setPadding(dp(2), dp(2), dp(2), dp(102));

        if (currentPage == PAGE_SCHEDULE) buildSchedulePage(body);
        else buildCabinetPage(body);

        scroll.addView(body);
        shell.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(shell, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View dock = buildFloatingDock();
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.gravity = Gravity.BOTTOM;
        dlp.setMargins(dp(16), 0, dp(16), dp(12));
        root.addView(dock, dlp);

        setContentView(root);
    }

    private View buildTopHeader() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setClipChildren(false);

        FrameLayout logo = new FrameLayout(this);
        logo.setElevation(dp(8));
        ImageView logoImg = new ImageView(this);
        logoImg.setImageResource(R.drawable.ic_app_logo_3d);
        logoImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logo.addView(logoImg, new FrameLayout.LayoutParams(dp(44), dp(44)));
        row.addView(logo, new LinearLayout.LayoutParams(dp(44), dp(44)));
        row.addView(spaceH(10));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView appTitle = new TextView(this);
        appTitle.setText("QMed");
        appTitle.setTextSize(20f);
        appTitle.setTypeface(Typeface.DEFAULT_BOLD);
        appTitle.setTextColor(MedTheme.textPrimary(lightTheme));
        titles.addView(appTitle);

        boolean isPro = ProEntitlementManager.isPro(this);
        TextView quotaTv = new TextView(this);
        quotaTv.setText(isPro ? t("Pro Active") : tf("Free %d/5 today", DailyQuotaManager.getRemaining(this, false)));
        quotaTv.setTextSize(11.5f);
        quotaTv.setTextColor(isPro ? MedTheme.primary(lightTheme) : MedTheme.textMuted(lightTheme));
        titles.addView(quotaTv);
        row.addView(titles);

        FrameLayout menuBtn = new FrameLayout(this);
        MedTheme.applyGlassDepth(menuBtn, 14, lightTheme, 8);
        MedTheme.attachPressScale(menuBtn);
        menuBtn.addView(MedTheme.vectorIcon(this, R.drawable.ic_menu, 20, MedTheme.textPrimary(lightTheme)),
                new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        menuBtn.setClickable(true);
        menuBtn.setOnClickListener(v -> showMenuSheet());
        row.addView(menuBtn, new LinearLayout.LayoutParams(dp(44), dp(44)));
        return row;
    }

    private View buildFloatingDock() {
        FrameLayout container = new FrameLayout(this);
        container.setClipChildren(false);
        container.setClipToPadding(false);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(MedTheme.floatingDockBg(this, lightTheme));
        bar.setPadding(dp(8), dp(6), dp(8), dp(6));
        bar.setElevation(dp(12));
        if (Build.VERSION.SDK_INT >= 28) {
            int sc = lightTheme ? Color.parseColor("#380D9488") : Color.parseColor("#66000000");
            bar.setOutlineAmbientShadowColor(sc);
            bar.setOutlineSpotShadowColor(sc);
        }

        bar.addView(dockTab(R.drawable.ic_clock, t("Schedule"), currentPage == PAGE_SCHEDULE, () -> {
            if (currentPage != PAGE_SCHEDULE) { currentPage = PAGE_SCHEDULE; rebuildUi(); }
        }));
        bar.addView(spaceH(134));
        bar.addView(dockTab(R.drawable.ic_pill, t("Cabinet"), currentPage == PAGE_CABINET, () -> {
            if (currentPage != PAGE_CABINET) { currentPage = PAGE_CABINET; rebuildUi(); }
        }));

        FrameLayout.LayoutParams barLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(62));
        barLp.gravity = Gravity.BOTTOM;
        barLp.topMargin = dp(10);
        container.addView(bar, barLp);

        LinearLayout fab = new LinearLayout(this);
        fab.setOrientation(LinearLayout.HORIZONTAL);
        fab.setGravity(Gravity.CENTER);
        fab.setBackground(MedTheme.luminousPill(this, 24));
        fab.setPadding(dp(18), 0, dp(18), 0);
        fab.setElevation(dp(14));
        if (Build.VERSION.SDK_INT >= 28) {
            fab.setOutlineAmbientShadowColor(Color.parseColor("#660D9488"));
            fab.setOutlineSpotShadowColor(Color.parseColor("#660D9488"));
        }
        fab.setClickable(true);
        MedTheme.attachPressScale(fab);
        fab.addView(MedTheme.vectorIcon(this, R.drawable.ic_plus, 18, Color.WHITE));
        fab.addView(spaceH(6));
        TextView ft = new TextView(this);
        ft.setText(t("Scan Rx"));
        ft.setTextSize(13f);
        ft.setTypeface(Typeface.DEFAULT_BOLD);
        ft.setTextColor(Color.WHITE);
        fab.addView(ft);
        fab.setOnClickListener(v -> showScanChooserSheet());

        FrameLayout.LayoutParams fabLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48));
        fabLp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        container.addView(fab, fabLp);
        return container;
    }

    private View dockTab(int iconRes, String label, boolean active, Runnable onTap) {
        LinearLayout tab = new LinearLayout(this);
        tab.setOrientation(LinearLayout.VERTICAL);
        tab.setGravity(Gravity.CENTER);
        tab.setClickable(true);
        tab.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        int col = active ? MedTheme.primary(lightTheme) : MedTheme.textMuted(lightTheme);

        ImageView iv = MedTheme.vectorIcon(this, iconRes, 20, col);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(20), dp(20));
        ilp.gravity = Gravity.CENTER_HORIZONTAL;
        tab.addView(iv, ilp);

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(11f);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setGravity(Gravity.CENTER);
        tv.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tv.setTextColor(col);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.gravity = Gravity.CENTER_HORIZONTAL;
        tlp.topMargin = dp(2);
        tab.addView(tv, tlp);
        tab.setOnClickListener(v -> onTap.run());
        return tab;
    }

    private void buildSchedulePage(LinearLayout parent) {
        List<MedModels.MedItem> meds = MedRepository.list(this);
        Set<String> takenSet = MedRepository.getTakenKeysToday(this);

        int totalDoses = 0;
        int takenCount = 0;
        String nextSlotPending = null;
        for (String slot : SLOTS) {
            for (MedModels.MedItem m : meds) {
                if (m.slots.contains(slot)) {
                    totalDoses++;
                    if (takenSet.contains(m.id + "|" + slot)) takenCount++;
                    else if (nextSlotPending == null) nextSlotPending = slot;
                }
            }
        }
        float ratio = totalDoses > 0 ? (takenCount / (float) totalDoses) : 0f;

        // 1. Dimensional 3D Liquid Glass Adherence Hero Card
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.HORIZONTAL);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setClipChildren(false);
        hero.setClipToPadding(false);
        MedTheme.applyGlassDepth(hero, 22, lightTheme, 10);
        hero.setPadding(dp(14), dp(14), dp(14), dp(14));

        MedCanvasViews.AdherenceRingView ring = new MedCanvasViews.AdherenceRingView(this);
        ring.setState(ratio, t("ADHERENCE"), MedTheme.primary(lightTheme),
                lightTheme ? Color.parseColor("#CCF1F5F9") : Color.parseColor("#33FFFFFF"),
                MedTheme.textPrimary(lightTheme));
        hero.addView(ring, new LinearLayout.LayoutParams(dp(92), dp(92)));
        hero.addView(spaceH(12));

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView head = new TextView(this);
        head.setText(tf("%d / %d taken today", takenCount, totalDoses));
        head.setTextSize(16.5f);
        head.setTypeface(Typeface.DEFAULT_BOLD);
        head.setTextColor(MedTheme.textPrimary(lightTheme));
        info.addView(head);

        TextView sub = new TextView(this);
        sub.setText(totalDoses == 0
                ? t("No saved medicines yet")
                : (nextSlotPending != null
                ? tf("Next Dose: %s", t(MedCardExporter.slotLabelKey(nextSlotPending)))
                : t("All caught up today!")));
        sub.setTextSize(12.5f);
        sub.setTextColor(MedTheme.primary(lightTheme));
        info.addView(sub);
        info.addView(spaceV(10));

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.addView(compactActionPill(R.drawable.ic_share, t("Share LINE"), true, v -> shareCaregiverCard(meds, takenSet)),
                new LinearLayout.LayoutParams(0, dp(36), 1.05f));
        btnRow.addView(spaceH(8));
        boolean remOn = MedReminderHelper.isEnabled(this);
        btnRow.addView(compactActionPill(R.drawable.ic_bell, t("Reminders"), remOn, v -> toggleReminders()),
                new LinearLayout.LayoutParams(0, dp(36), 1f));
        info.addView(btnRow);
        hero.addView(info);
        parent.addView(hero);
        parent.addView(spaceV(12));

        // 2. Time-Slot Segmented Filter Row
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setClipChildren(false);
        LinearLayout chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipRow.setClipChildren(false);
        chipRow.addView(filterChip("ALL", t("All")));
        for (String slot : SLOTS) {
            chipRow.addView(spaceH(6));
            chipRow.addView(filterChip(slot, t(MedCardExporter.slotLabelKey(slot))));
        }
        hsv.addView(chipRow);
        parent.addView(hsv);
        parent.addView(spaceV(12));

        // 3. Pill Timeline Cards grouped by selected slot(s)
        List<String> displaySlots = "ALL".equals(selectedSlot) ? Arrays.asList(SLOTS) : Arrays.asList(selectedSlot);
        int cardsAdded = 0;
        for (String slot : displaySlots) {
            List<MedModels.MedItem> slotMeds = new ArrayList<>();
            for (MedModels.MedItem m : meds) {
                if (m.slots.contains(slot)) slotMeds.add(m);
            }
            if (slotMeds.isEmpty()) continue;

            LinearLayout secHdr = new LinearLayout(this);
            secHdr.setOrientation(LinearLayout.HORIZONTAL);
            secHdr.setGravity(Gravity.CENTER_VERTICAL);
            View dot = new View(this);
            dot.setBackground(MedTheme.solidPill(this, 6, MedTheme.slotColor(slot)));
            secHdr.addView(dot, new LinearLayout.LayoutParams(dp(10), dp(10)));
            secHdr.addView(spaceH(8));
            TextView stv = new TextView(this);
            stv.setText(t(MedCardExporter.slotLabelKey(slot)));
            stv.setTextSize(14f);
            stv.setTypeface(Typeface.DEFAULT_BOLD);
            stv.setTextColor(MedTheme.textPrimary(lightTheme));
            secHdr.addView(stv);
            parent.addView(secHdr);
            parent.addView(spaceV(6));

            for (MedModels.MedItem m : slotMeds) {
                parent.addView(buildTimelineCard(m, slot, takenSet.contains(m.id + "|" + slot)));
                parent.addView(spaceV(9));
                cardsAdded++;
            }
        }

        if (cardsAdded == 0) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER);
            MedTheme.applyGlassDepth(empty, 20, lightTheme, 8);
            empty.setPadding(dp(20), dp(26), dp(20), dp(26));
            ImageView hero3d = new ImageView(this);
            hero3d.setImageResource(R.drawable.ic_app_logo_3d);
            hero3d.setScaleType(ImageView.ScaleType.FIT_CENTER);
            empty.addView(hero3d, new LinearLayout.LayoutParams(dp(74), dp(74)));
            empty.addView(spaceV(10));
            TextView et = new TextView(this);
            et.setText(t("No medicines in this slot — tap + Scan Rx below"));
            et.setTextSize(13.5f);
            et.setGravity(Gravity.CENTER);
            et.setTextColor(MedTheme.textMuted(lightTheme));
            empty.addView(et);
            parent.addView(empty);
        }
    }

    private View buildTimelineCard(MedModels.MedItem m, String slot, boolean taken) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        MedTheme.applyGlassDepth(card, 18, lightTheme, 9);
        MedTheme.attachPressScale(card);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setClickable(true);
        card.setOnClickListener(v -> showMedDetailDialog(m));

        View bar = new View(this);
        bar.setBackground(MedTheme.solidPill(this, 4, MedTheme.slotColor(slot)));
        card.addView(bar, new LinearLayout.LayoutParams(dp(4), dp(42)));
        card.addView(spaceH(12));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView nameTv = new TextView(this);
        nameTv.setText(m.name);
        nameTv.setTextSize(15f);
        nameTv.setTypeface(Typeface.DEFAULT_BOLD);
        nameTv.setTextColor(MedTheme.textPrimary(lightTheme));
        nameTv.setMaxLines(1);
        nameTv.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(nameTv);

        TextView subTv = new TextView(this);
        subTv.setText(m.dosage + " · " + t(MedCardExporter.mealLabelKey(m.mealTiming)));
        subTv.setTextSize(12.5f);
        subTv.setTextColor(MedTheme.textMuted(lightTheme));
        textCol.addView(subTv);

        card.addView(textCol);
        card.addView(spaceH(8));

        LinearLayout takeBtn = new LinearLayout(this);
        takeBtn.setOrientation(LinearLayout.HORIZONTAL);
        takeBtn.setGravity(Gravity.CENTER);
        takeBtn.setBackground(taken
                ? MedTheme.luminousPill(this, 16)
                : MedTheme.mutedPill(this, 16, lightTheme));
        takeBtn.setElevation(taken ? dp(6) : dp(2));
        takeBtn.setPadding(dp(12), dp(8), dp(12), dp(8));
        takeBtn.setClickable(true);
        MedTheme.attachPressScale(takeBtn);
        if (taken) {
            takeBtn.addView(MedTheme.vectorIcon(this, R.drawable.ic_check, 14, Color.WHITE));
            takeBtn.addView(spaceH(4));
        }
        TextView btnTxt = new TextView(this);
        btnTxt.setText(taken ? t("Taken") : t("Take"));
        btnTxt.setTextSize(12f);
        btnTxt.setTypeface(Typeface.DEFAULT_BOLD);
        btnTxt.setTextColor(taken ? Color.WHITE : MedTheme.primary(lightTheme));
        takeBtn.addView(btnTxt);
        takeBtn.setOnClickListener(v -> {
            MedRepository.toggleTakenToday(this, m.id, slot);
            rebuildUi();
        });
        card.addView(takeBtn);
        return card;
    }

    private void buildCabinetPage(LinearLayout parent) {
        LinearLayout searchCard = new LinearLayout(this);
        searchCard.setOrientation(LinearLayout.HORIZONTAL);
        searchCard.setGravity(Gravity.CENTER_VERTICAL);
        MedTheme.applyGlassDepth(searchCard, 16, lightTheme, 8);
        searchCard.setPadding(dp(12), dp(4), dp(12), dp(4));
        searchCard.addView(MedTheme.vectorIcon(this, R.drawable.ic_search, 18, MedTheme.textMuted(lightTheme)));
        searchCard.addView(spaceH(8));

        EditText searchEt = new EditText(this);
        searchEt.setHint(t("Search medicine name or warning..."));
        searchEt.setText(searchQuery);
        searchEt.setSingleLine(true);
        searchEt.setBackground(null);
        searchEt.setTextSize(13.5f);
        searchEt.setTextColor(MedTheme.textPrimary(lightTheme));
        searchEt.setHintTextColor(MedTheme.textMuted(lightTheme));
        searchEt.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                searchQuery = s.toString();
                refreshCabinetList();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        searchCard.addView(searchEt, new LinearLayout.LayoutParams(0, dp(42), 1f));
        parent.addView(searchCard);
        parent.addView(spaceV(12));

        cabinetListHost = new LinearLayout(this);
        cabinetListHost.setOrientation(LinearLayout.VERTICAL);
        cabinetListHost.setClipChildren(false);
        cabinetListHost.setClipToPadding(false);
        parent.addView(cabinetListHost);
        refreshCabinetList();
    }

    private void refreshCabinetList() {
        if (cabinetListHost == null) return;
        cabinetListHost.removeAllViews();
        List<MedModels.MedItem> meds = MedRepository.list(this);
        String q = searchQuery.trim().toLowerCase();
        int shown = 0;
        for (MedModels.MedItem m : meds) {
            if (!q.isEmpty() && !m.name.toLowerCase().contains(q) && !m.warningNote.toLowerCase().contains(q)) continue;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            MedTheme.applyGlassDepth(card, 18, lightTheme, 9);
            MedTheme.attachPressScale(card);
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            card.setClickable(true);
            card.setOnClickListener(v -> showMedDetailDialog(m));

            TextView nm = new TextView(this);
            nm.setText(m.name);
            nm.setTextSize(15.5f);
            nm.setTypeface(Typeface.DEFAULT_BOLD);
            nm.setTextColor(MedTheme.textPrimary(lightTheme));
            card.addView(nm);

            TextView sub = new TextView(this);
            sub.setText(m.dosage + " · " + t(MedCardExporter.mealLabelKey(m.mealTiming)) + " · " + MedCardExporter.joinSlotLabels(this, m.slots));
            sub.setTextSize(12.5f);
            sub.setTextColor(MedTheme.primary(lightTheme));
            card.addView(sub);

            if (!m.warningNote.isEmpty()) {
                TextView wn = new TextView(this);
                wn.setText(m.warningNote);
                wn.setTextSize(12f);
                wn.setTextColor(MedTheme.textMuted(lightTheme));
                wn.setMaxLines(2);
                wn.setEllipsize(TextUtils.TruncateAt.END);
                card.addView(spaceV(4));
                card.addView(wn);
            }
            cabinetListHost.addView(card);
            cabinetListHost.addView(spaceV(10));
            shown++;
        }
        if (shown == 0) {
            TextView empty = new TextView(this);
            empty.setText(t("No saved medicines yet"));
            empty.setTextSize(13.5f);
            empty.setGravity(Gravity.CENTER);
            empty.setTextColor(MedTheme.textMuted(lightTheme));
            empty.setPadding(dp(16), dp(28), dp(16), dp(28));
            cabinetListHost.addView(empty);
        }
    }

    private View filterChip(String slotKey, String label) {
        boolean sel = slotKey.equals(selectedSlot);
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(12.5f);
        tv.setTypeface(sel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tv.setTextColor(sel ? Color.WHITE : MedTheme.textPrimary(lightTheme));
        tv.setBackground(sel ? MedTheme.luminousPill(this, 16) : MedTheme.mutedPill(this, 16, lightTheme));
        tv.setElevation(sel ? dp(6) : dp(2));
        tv.setPadding(dp(14), dp(7), dp(14), dp(7));
        tv.setClickable(true);
        MedTheme.attachPressScale(tv);
        tv.setOnClickListener(v -> { selectedSlot = slotKey; rebuildUi(); });
        return tv;
    }

    private View compactActionPill(int iconRes, String label, boolean accent, View.OnClickListener click) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.HORIZONTAL);
        b.setGravity(Gravity.CENTER);
        b.setBackground(accent ? MedTheme.luminousPill(this, 14) : MedTheme.mutedPill(this, 14, lightTheme));
        b.setElevation(accent ? dp(6) : dp(2));
        b.setPadding(dp(8), 0, dp(8), 0);
        b.setClickable(true);
        MedTheme.attachPressScale(b);
        b.addView(MedTheme.vectorIcon(this, iconRes, 14, accent ? Color.WHITE : MedTheme.textPrimary(lightTheme)));
        b.addView(spaceH(4));
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(11f);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(accent ? Color.WHITE : MedTheme.textPrimary(lightTheme));
        b.addView(tv);
        b.setOnClickListener(click);
        return b;
    }

    private void showMedDetailDialog(MedModels.MedItem m) {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackground(MedTheme.modalSurface(this, 24, lightTheme));
        outer.setElevation(dp(18));
        outer.setPadding(dp(18), dp(18), dp(18), dp(18));

        TextView title = new TextView(this);
        title.setText(m.name);
        title.setTextSize(18f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(MedTheme.textPrimary(lightTheme));
        outer.addView(title);

        TextView sub = new TextView(this);
        sub.setText(m.dosage + " · " + t(MedCardExporter.mealLabelKey(m.mealTiming)));
        sub.setTextSize(13.5f);
        sub.setTypeface(Typeface.DEFAULT_BOLD);
        sub.setTextColor(MedTheme.primary(lightTheme));
        outer.addView(sub);
        outer.addView(spaceV(10));

        LinearLayout slotBox = new LinearLayout(this);
        slotBox.setOrientation(LinearLayout.VERTICAL);
        slotBox.setBackground(MedTheme.modalInput(this, 14, lightTheme));
        slotBox.setPadding(dp(12), dp(10), dp(12), dp(10));
        TextView slLbl = new TextView(this);
        slLbl.setText(t("Daily Slots") + ": " + MedCardExporter.joinSlotLabels(this, m.slots));
        slLbl.setTextSize(13f);
        slLbl.setTypeface(Typeface.DEFAULT_BOLD);
        slLbl.setTextColor(MedTheme.textPrimary(lightTheme));
        slotBox.addView(slLbl);
        if (!m.warningNote.isEmpty()) {
            slotBox.addView(spaceV(4));
            TextView wn = new TextView(this);
            wn.setText(m.warningNote);
            wn.setTextSize(12.5f);
            wn.setTextColor(MedTheme.textMuted(lightTheme));
            slotBox.addView(wn);
        }
        outer.addView(slotBox);
        outer.addView(spaceV(10));

        if (m.imagePath != null && !m.imagePath.isEmpty()) {
            Bitmap thumb = decodeSampledBitmap(m.imagePath, 720, 420);
            if (thumb != null) {
                ImageView iv = new ImageView(this);
                iv.setImageBitmap(thumb);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setBackground(MedTheme.modalInput(this, 12, lightTheme));
                iv.setClipToOutline(true);
                iv.setClickable(true);
                iv.setOnClickListener(v -> showFullPhotoDialog(m.imagePath));
                outer.addView(iv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(130)));
                TextView hint = new TextView(this);
                hint.setText(t("Tap photo to zoom"));
                hint.setTextSize(11f);
                hint.setGravity(Gravity.CENTER);
                hint.setTextColor(MedTheme.textMuted(lightTheme));
                outer.addView(hint);
                outer.addView(spaceV(10));
            }
        }

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.addView(actionButton(R.drawable.ic_edit, t("Edit"), false, v -> {
            dlg.dismiss();
            showEditMedDialog(m, true);
        }), new LinearLayout.LayoutParams(0, dp(46), 1f));
        actions.addView(spaceH(8));
        actions.addView(actionButton(R.drawable.ic_close, t("Delete"), false, v -> {
            MedRepository.delete(this, m.id);
            dlg.dismiss();
            rebuildUi();
        }), new LinearLayout.LayoutParams(0, dp(46), 1f));
        outer.addView(actions);
        outer.addView(spaceV(8));
        outer.addView(actionButton(R.drawable.ic_check, t("Close"), true, v -> dlg.dismiss()));

        dlg.setContentView(outer);
        styleModalWindow(dlg, 390);
        dlg.show();
    }

    private void showEditMedDialog(MedModels.MedItem med, boolean isExisting) {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackground(MedTheme.modalSurface(this, 24, lightTheme));
        outer.setElevation(dp(18));
        outer.setPadding(dp(18), dp(18), dp(18), dp(18));

        TextView head = new TextView(this);
        head.setText(t("Review & Save Medicine"));
        head.setTextSize(17.5f);
        head.setTypeface(Typeface.DEFAULT_BOLD);
        head.setTextColor(MedTheme.textPrimary(lightTheme));
        outer.addView(head);
        outer.addView(spaceV(10));

        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        EditText nameEt = inputField(t("Medicine Name"), med.name);
        box.addView(nameEt);
        box.addView(spaceV(8));

        EditText doseEt = inputField(t("Dosage (e.g., 1 tablet)"), med.dosage);
        box.addView(doseEt);
        box.addView(spaceV(10));

        TextView mealHdr = new TextView(this);
        mealHdr.setText(t("Meal Timing"));
        mealHdr.setTextSize(12f);
        mealHdr.setTypeface(Typeface.DEFAULT_BOLD);
        mealHdr.setTextColor(MedTheme.textMuted(lightTheme));
        box.addView(mealHdr);
        box.addView(spaceV(4));

        final String[] pickedMeal = { med.mealTiming != null ? med.mealTiming : MedModels.MEAL_AFTER };
        HorizontalScrollView mHsv = new HorizontalScrollView(this);
        mHsv.setHorizontalScrollBarEnabled(false);
        LinearLayout mRow = new LinearLayout(this);
        TextView[] mViews = new TextView[MEALS.length];
        Runnable paintMeals = () -> {
            for (int i = 0; i < MEALS.length; i++) {
                boolean sel = MEALS[i].equals(pickedMeal[0]);
                mViews[i].setBackground(sel ? MedTheme.luminousPill(this, 14) : MedTheme.modalInput(this, 14, lightTheme));
                mViews[i].setTextColor(sel ? Color.WHITE : MedTheme.textPrimary(lightTheme));
            }
        };
        for (int i = 0; i < MEALS.length; i++) {
            final int idx = i;
            TextView tv = new TextView(this);
            tv.setText(t(MedCardExporter.mealLabelKey(MEALS[i])));
            tv.setTextSize(12f);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setPadding(dp(12), dp(6), dp(12), dp(6));
            tv.setOnClickListener(v -> { pickedMeal[0] = MEALS[idx]; paintMeals.run(); });
            mViews[i] = tv;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.leftMargin = dp(6);
            mRow.addView(tv, lp);
        }
        paintMeals.run();
        mHsv.addView(mRow);
        box.addView(mHsv);
        box.addView(spaceV(10));

        TextView slotHdr = new TextView(this);
        slotHdr.setText(t("Time Slots"));
        slotHdr.setTextSize(12f);
        slotHdr.setTypeface(Typeface.DEFAULT_BOLD);
        slotHdr.setTextColor(MedTheme.textMuted(lightTheme));
        box.addView(slotHdr);
        box.addView(spaceV(4));

        final List<String> pickedSlots = new ArrayList<>(med.slots);
        if (pickedSlots.isEmpty()) pickedSlots.add(MedModels.SLOT_MORNING);
        HorizontalScrollView sHsv = new HorizontalScrollView(this);
        sHsv.setHorizontalScrollBarEnabled(false);
        LinearLayout sRow = new LinearLayout(this);
        TextView[] sViews = new TextView[SLOTS.length];
        Runnable paintSlots = () -> {
            for (int i = 0; i < SLOTS.length; i++) {
                boolean sel = pickedSlots.contains(SLOTS[i]);
                sViews[i].setBackground(sel
                        ? MedTheme.solidPill(this, 14, MedTheme.slotColor(SLOTS[i]))
                        : MedTheme.modalInput(this, 14, lightTheme));
                sViews[i].setTextColor(sel ? Color.WHITE : MedTheme.textPrimary(lightTheme));
            }
        };
        for (int i = 0; i < SLOTS.length; i++) {
            final String key = SLOTS[i];
            TextView tv = new TextView(this);
            tv.setText(t(MedCardExporter.slotLabelKey(key)));
            tv.setTextSize(12f);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setPadding(dp(12), dp(6), dp(12), dp(6));
            tv.setOnClickListener(v -> {
                if (pickedSlots.contains(key)) {
                    if (pickedSlots.size() > 1) pickedSlots.remove(key);
                } else pickedSlots.add(key);
                paintSlots.run();
            });
            sViews[i] = tv;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.leftMargin = dp(6);
            sRow.addView(tv, lp);
        }
        paintSlots.run();
        sHsv.addView(sRow);
        box.addView(sHsv);
        box.addView(spaceV(10));

        EditText warnEt = inputField(t("Warning / Usage Note"), med.warningNote);
        warnEt.setSingleLine(false);
        warnEt.setMinLines(2);
        box.addView(warnEt);

        sv.addView(box);
        outer.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        outer.addView(spaceV(10));

        outer.addView(actionButton(R.drawable.ic_save, t("Save Medicine"), true, v -> {
            String nm = nameEt.getText().toString().trim();
            med.name = nm.isEmpty() ? "Medicine" : nm;
            String ds = doseEt.getText().toString().trim();
            med.dosage = ds.isEmpty() ? "1 tablet" : ds;
            med.mealTiming = pickedMeal[0];
            med.slots = new ArrayList<>(pickedSlots);
            med.warningNote = warnEt.getText().toString().trim();
            MedRepository.upsert(this, med);
            dlg.dismiss();
            Toast.makeText(this, t("Medicine saved"), Toast.LENGTH_SHORT).show();
            rebuildUi();
        }));
        outer.addView(spaceV(8));
        outer.addView(actionButton(R.drawable.ic_close, t("Cancel"), false, v -> dlg.dismiss()));

        dlg.setContentView(outer);
        styleModalWindow(dlg, 395);
        int maxH = Math.round(getResources().getDisplayMetrics().heightPixels * 0.85f);
        sv.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.min(maxH - dp(165), dp(370))));
        dlg.show();
    }

    private void showScanChooserSheet() {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(MedTheme.modalSurface(this, 24, lightTheme));
        sheet.setElevation(dp(18));
        sheet.setPadding(dp(18), dp(18), dp(18), dp(18));

        TextView head = new TextView(this);
        head.setText(t("Scan Prescription / Pill Bag"));
        head.setTextSize(16.5f);
        head.setTypeface(Typeface.DEFAULT_BOLD);
        head.setTextColor(MedTheme.textPrimary(lightTheme));
        sheet.addView(head);
        sheet.addView(spaceV(12));

        sheet.addView(actionButton(R.drawable.ic_camera, t("Take Label Photo"), true, v -> { dlg.dismiss(); openCameraCapture(); }));
        sheet.addView(spaceV(8));
        sheet.addView(actionButton(R.drawable.ic_photo, t("Select Label Photo"), false, v -> { dlg.dismiss(); openGalleryPicker(); }));
        sheet.addView(spaceV(8));
        sheet.addView(actionButton(R.drawable.ic_plus, t("Add Medicine Manually"), false, v -> {
            dlg.dismiss();
            List<String> defSlots = new ArrayList<>();
            defSlots.add(MedModels.SLOT_MORNING);
            defSlots.add(MedModels.SLOT_EVENING);
            showEditMedDialog(new MedModels.MedItem("med_" + System.currentTimeMillis(), "", "1 tablet",
                    MedModels.MEAL_AFTER, defSlots, "", "", System.currentTimeMillis()), false);
        }));

        dlg.setContentView(sheet);
        styleModalWindow(dlg, 360);
        dlg.show();
    }

    private void showMenuSheet() {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(MedTheme.modalSurface(this, 24, lightTheme));
        sheet.setElevation(dp(18));
        sheet.setPadding(dp(18), dp(16), dp(18), dp(18));

        TextView title = new TextView(this);
        title.setText(t("More & Settings"));
        title.setTextSize(16.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(MedTheme.textPrimary(lightTheme));
        sheet.addView(title);
        sheet.addView(spaceV(12));

        sheet.addView(actionButton(R.drawable.ic_theme_moon,
                lightTheme ? t("Switch to Deep Aqua Dark") : t("Switch to Ceramic Mint Glass"), false, v -> {
                    lightTheme = !lightTheme;
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_LIGHT, lightTheme).apply();
                    dlg.dismiss();
                    rebuildUi();
                }));
        sheet.addView(spaceV(8));

        sheet.addView(actionButton(R.drawable.ic_language,
                AppLang.isThai(this) ? t("ภาษา: ไทย -> English") : t("Language: English -> ไทย"), false, v -> {
                    AppLang.toggle(this);
                    dlg.dismiss();
                    rebuildUi();
                }));
        sheet.addView(spaceV(8));

        boolean isPro = ProEntitlementManager.isPro(this);
        String price = ProEntitlementManager.getDisplayPrice(this);
        if (!isPro) {
            sheet.addView(actionButton(R.drawable.ic_play, t("Watch Ad for +2 Free Credits"), false, v -> {
                dlg.dismiss();
                if (adMobManager == null) adMobManager = new AdMobRewardedManager(this);
                adMobManager.showRewardedAd(this, () -> {
                    DailyQuotaManager.grantBonus(this, 2);
                    rebuildUi();
                    Toast.makeText(this, t("Earned +2 free credits!"), Toast.LENGTH_LONG).show();
                }, msg -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show());
            }));
            sheet.addView(spaceV(8));
        }
        sheet.addView(actionButton(R.drawable.ic_crown,
                isPro ? t("QMed Pro Active (Unlimited)") : tf("Unlock QMed Pro (%s Lifetime)", price),
                !isPro, v -> { dlg.dismiss(); if (!isPro) showProPaywallDialog(); }));
        sheet.addView(spaceV(8));

        sheet.addView(actionButton(R.drawable.ic_crown, t("Restore Purchase"), false, v -> {
            dlg.dismiss();
            proManager.restorePurchases();
        }));
        sheet.addView(spaceV(12));

        LinearLayout engineCard = new LinearLayout(this);
        engineCard.setOrientation(LinearLayout.VERTICAL);
        engineCard.setBackground(MedTheme.modalInput(this, 14, lightTheme));
        engineCard.setPadding(dp(12), dp(10), dp(12), dp(10));
        TextView eh = new TextView(this);
        eh.setText(t("Offline Rx AI Engine"));
        eh.setTextSize(13f);
        eh.setTypeface(Typeface.DEFAULT_BOLD);
        eh.setTextColor(MedTheme.textPrimary(lightTheme));
        engineCard.addView(eh);
        TextView eb = new TextView(this);
        String statusStr = engineState == EngineState.READY ? t("Thai/EN Rx AI Ready 100%")
                : (engineState == EngineState.LOADING ? t("Preparing offline Thai/EN Rx AI...")
                : tf("Failed to load AI model: %s", engineError));
        eb.setText(statusStr + "\n" + t("Prescriptions & pill schedules stay 100% on your phone. Zero cloud uploads."));
        eb.setTextSize(12f);
        eb.setTextColor(MedTheme.textMuted(lightTheme));
        engineCard.addView(eb);
        sheet.addView(engineCard);

        dlg.setContentView(sheet);
        styleModalWindow(dlg, 380);
        dlg.show();
    }

    private void showProPaywallDialog() {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(MedTheme.modalSurface(this, 24, lightTheme));
        box.setElevation(dp(18));
        box.setPadding(dp(18), dp(18), dp(18), dp(18));

        String price = ProEntitlementManager.getDisplayPrice(this);
        TextView title = new TextView(this);
        title.setText(tf("Unlock QMed Pro (%s · One-Time)", price));
        title.setTextSize(17.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(MedTheme.textPrimary(lightTheme));
        box.addView(title);
        box.addView(spaceV(6));

        TextView sub = new TextView(this);
        sub.setText(t("Care for your whole family offline — unlimited Rx label scans, caregiver PNG cards & smart slot reminders."));
        sub.setTextSize(13f);
        sub.setTextColor(MedTheme.textMuted(lightTheme));
        box.addView(sub);
        box.addView(spaceV(12));

        String[] perks = {
                t("Unlimited Thai & English pill bag OCR scans"),
                t("1-tap Caregiver Schedule Card PNG for LINE family groups"),
                t("Ad-free forever — 100% private health records on device")
        };
        for (String pk : perks) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(MedTheme.vectorIcon(this, R.drawable.ic_check, 16, MedTheme.primary(lightTheme)));
            row.addView(spaceH(8));
            TextView tv = new TextView(this);
            tv.setText(pk);
            tv.setTextSize(13f);
            tv.setTextColor(MedTheme.textPrimary(lightTheme));
            row.addView(tv);
            box.addView(row);
            box.addView(spaceV(6));
        }

        box.addView(spaceV(8));
        box.addView(actionButton(R.drawable.ic_play, t("Watch Ad for +2 Free Credits"), false, v -> {
            dlg.dismiss();
            if (adMobManager == null) adMobManager = new AdMobRewardedManager(this);
            adMobManager.showRewardedAd(this, () -> {
                DailyQuotaManager.grantBonus(this, 2);
                rebuildUi();
                Toast.makeText(this, t("Earned +2 free credits!"), Toast.LENGTH_LONG).show();
            }, msg -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show());
        }));
        box.addView(spaceV(8));
        box.addView(actionButton(R.drawable.ic_crown, tf("Buy Lifetime Pro (%s)", price), true, v -> {
            dlg.dismiss();
            proManager.launchPurchase();
        }));
        box.addView(spaceV(8));
        box.addView(actionButton(R.drawable.ic_close, t("Close"), false, v -> dlg.dismiss()));

        dlg.setContentView(box);
        styleModalWindow(dlg, 385);
        dlg.show();
    }

    private void showFullPhotoDialog(String imagePath) {
        if (imagePath == null || imagePath.isEmpty()) return;
        Bitmap bmp = decodeSampledBitmap(imagePath, 1600, 1600);
        if (bmp == null) return;
        Dialog dlg = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#07131B"));
        root.setPadding(dp(12), dp(14), dp(12), dp(14));

        final boolean[] zoomed = { false };
        FrameLayout canvas = new FrameLayout(this);
        canvas.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        Runnable renderPhoto = () -> {
            canvas.removeAllViews();
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(bmp);
            if (!zoomed[0]) {
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                canvas.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            } else {
                ScrollView vScroll = new ScrollView(this);
                HorizontalScrollView hScroll = new HorizontalScrollView(this);
                int targetW = Math.max(bmp.getWidth(), getResources().getDisplayMetrics().widthPixels * 2);
                int targetH = Math.round((float) targetW * bmp.getHeight() / Math.max(1, bmp.getWidth()));
                iv.setScaleType(ImageView.ScaleType.FIT_XY);
                hScroll.addView(iv, new ViewGroup.LayoutParams(targetW, targetH));
                vScroll.addView(hScroll);
                canvas.addView(vScroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }
        };
        renderPhoto.run();
        root.addView(canvas);
        root.addView(spaceV(10));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        TextView zoomBtn = new TextView(this);
        zoomBtn.setText(t("Zoom 100%"));
        zoomBtn.setGravity(Gravity.CENTER);
        zoomBtn.setTypeface(Typeface.DEFAULT_BOLD);
        zoomBtn.setTextColor(Color.WHITE);
        zoomBtn.setBackground(MedTheme.solidPill(this, 16, Color.parseColor("#33FFFFFF")));
        zoomBtn.setOnClickListener(v -> {
            zoomed[0] = !zoomed[0];
            zoomBtn.setText(zoomed[0] ? t("Fit Screen") : t("Zoom 100%"));
            renderPhoto.run();
        });
        bar.addView(zoomBtn, new LinearLayout.LayoutParams(0, dp(46), 1f));
        bar.addView(spaceH(10));
        bar.addView(actionButton(R.drawable.ic_close, t("Close"), true, v -> dlg.dismiss()),
                new LinearLayout.LayoutParams(0, dp(46), 1f));
        root.addView(bar);
        dlg.setContentView(root);
        dlg.show();
    }

    private void toggleReminders() {
        boolean next = !MedReminderHelper.isEnabled(this);
        if (next && Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{ "android.permission.POST_NOTIFICATIONS" }, REQ_NOTIF_PERM);
            return;
        }
        MedReminderHelper.setEnabled(this, next);
        Toast.makeText(this, t(next ? "Reminders scheduled: 08:00, 12:00, 18:00, 21:00" : "Reminders paused"), Toast.LENGTH_SHORT).show();
        rebuildUi();
    }

    private void shareCaregiverCard(List<MedModels.MedItem> meds, Set<String> takenSet) {
        if (meds.isEmpty()) {
            showScanChooserSheet();
            return;
        }
        executor.execute(() -> {
            try {
                File png = MedCardExporter.exportSchedulePng(this, meds, takenSet);
                Uri u = MedShareProvider.getUriForFile(png);
                runOnUiThread(() -> startActivity(Intent.createChooser(
                        new Intent(Intent.ACTION_SEND).setType("image/png")
                                .putExtra(Intent.EXTRA_STREAM, u)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                        t("Share LINE"))));
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, tf("Export failed: %s", e.getMessage()), Toast.LENGTH_LONG).show());
            }
        });
    }

    private void openGalleryPicker() {
        Intent i = Build.VERSION.SDK_INT >= 33
                ? new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*")
                : new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i, REQ_PICK_IMAGE);
    }

    private void openCameraCapture() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA_PERM);
            return;
        }
        File f = new File(MedShareProvider.getSharedDir(this), "rx_" + System.currentTimeMillis() + ".jpg");
        pendingCameraUri = MedShareProvider.getUriForFile(f);
        Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, pendingCameraUri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        startActivityForResult(i, REQ_CAMERA);
    }

    @Override
    public void onRequestPermissionsResult(int rc, String[] perms, int[] res) {
        if (rc == REQ_CAMERA_PERM) {
            if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) openCameraCapture();
            else Toast.makeText(this, t("Camera permission is required to scan pill labels"), Toast.LENGTH_LONG).show();
        } else if (rc == REQ_NOTIF_PERM) {
            MedReminderHelper.setEnabled(this, true);
            Toast.makeText(this, t("Reminders scheduled: 08:00, 12:00, 18:00, 21:00"), Toast.LENGTH_SHORT).show();
            rebuildUi();
        }
    }

    @Override
    protected void onActivityResult(int rc, int resCode, Intent data) {
        if (resCode != RESULT_OK) return;
        if (rc == REQ_PICK_IMAGE && data != null && data.getData() != null) processLabelUri(data.getData());
        else if (rc == REQ_CAMERA && pendingCameraUri != null) processLabelUri(pendingCameraUri);
    }

    private void processLabelUri(Uri uri) {
        boolean pro = ProEntitlementManager.isPro(this);
        if (!DailyQuotaManager.canScan(this, pro)) {
            Toast.makeText(this, t("Daily free limit (5/5) reached — Unlock Pro for unlimited scans"), Toast.LENGTH_LONG).show();
            showProPaywallDialog();
            return;
        }
        scanning = true;
        rebuildUi();
        executor.execute(() -> {
            try {
                ensureEngineLoaded();
                File photo = persistScanPhoto(uri);
                String ocr = QTensorOcrNative.nativeRunTextFile(nativeHandle, photo.getAbsolutePath());
                String nlpJson = nlpReady ? QTensorOcrNative.nativeAnalyzeNlpJson(nativeHandle, ocr) : "";
                MedModels.MedItem parsed = MedLabelParser.parse(ocr, nlpJson);
                parsed.imagePath = photo.getAbsolutePath();
                DailyQuotaManager.consumeOne(this, pro);
                runOnUiThread(() -> {
                    scanning = false;
                    rebuildUi();
                    showEditMedDialog(parsed, false);
                });
            } catch (Throwable t) {
                Log.e("QMedScan", "scan failed", t);
                runOnUiThread(() -> {
                    scanning = false;
                    rebuildUi();
                    Toast.makeText(this, tf("Failed to load AI model: %s", t.getMessage()), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private File persistScanPhoto(Uri uri) throws Exception {
        File dir = new File(getFilesDir(), "rx_photos");
        if (!dir.exists()) dir.mkdirs();
        File dst = new File(dir, "rx_" + System.currentTimeMillis() + ".jpg");
        try (InputStream in = getContentResolver().openInputStream(uri);
             FileOutputStream out = new FileOutputStream(dst)) {
            if (in == null) throw new IllegalStateException("Cannot open image");
            byte[] buf = new byte[32768];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
        }
        return dst;
    }

    private Bitmap decodeSampledBitmap(String path, int reqW, int reqH) {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, opts);
        int inSampleSize = 1;
        while ((opts.outHeight / inSampleSize) > reqH && (opts.outWidth / inSampleSize) > reqW) inSampleSize *= 2;
        opts.inSampleSize = inSampleSize;
        opts.inJustDecodeBounds = false;
        return BitmapFactory.decodeFile(path, opts);
    }

    private EditText inputField(String hint, String value) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setText(value);
        et.setTextSize(13.5f);
        et.setTextColor(MedTheme.textPrimary(lightTheme));
        et.setHintTextColor(MedTheme.textMuted(lightTheme));
        et.setBackground(MedTheme.modalInput(this, 12, lightTheme));
        et.setPadding(dp(12), dp(10), dp(12), dp(10));
        return et;
    }

    private View actionButton(int iconRes, String label, boolean primary, View.OnClickListener click) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.HORIZONTAL);
        b.setGravity(Gravity.CENTER);
        b.setBackground(primary ? MedTheme.luminousPill(this, 16) : MedTheme.modalInput(this, 16, lightTheme));
        b.setElevation(primary ? dp(6) : dp(2));
        b.setPadding(dp(14), dp(12), dp(14), dp(12));
        b.setClickable(true);
        MedTheme.attachPressScale(b);
        b.addView(MedTheme.vectorIcon(this, iconRes, 17, primary ? Color.WHITE : MedTheme.textPrimary(lightTheme)));
        b.addView(spaceH(8));
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(13.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(primary ? Color.WHITE : MedTheme.textPrimary(lightTheme));
        b.addView(tv);
        b.setOnClickListener(click);
        return b;
    }

    private void styleModalWindow(Dialog dlg, int maxWidthDp) {
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.76f);
            if (Build.VERSION.SDK_INT >= 31) {
                w.setBackgroundBlurRadius(dp(22));
            }
            int screenW = getResources().getDisplayMetrics().widthPixels;
            w.setLayout(Math.min(screenW - dp(24), dp(maxWidthDp)), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private View spaceH(int dpVal) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(dpVal), 1));
        return v;
    }

    private View spaceV(int dpVal) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(dpVal)));
        return v;
    }
}

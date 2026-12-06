package com.pmdeveloper.qmed;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import java.util.List;

/**
 * Displays a local reminder notification when a medication time slot arrives.
 */
public class MedReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!MedReminderHelper.isEnabled(context)) return;
        String slot = intent != null ? intent.getStringExtra("slot") : MedModels.SLOT_MORNING;
        if (slot == null) slot = MedModels.SLOT_MORNING;

        List<MedModels.MedItem> meds = MedRepository.list(context);
        int pendingCount = 0;
        for (MedModels.MedItem m : meds) {
            if (m.slots.contains(slot) && !MedRepository.isTakenToday(context, m.id, slot)) {
                pendingCount++;
            }
        }
        if (pendingCount == 0) return;

        MedReminderHelper.ensureChannel(context);
        Intent open = new Intent(context, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String title = "QMed · " + AppLang.t(context, MedCardExporter.slotLabelKey(slot));
        String body = pendingCount + " " + (AppLang.isThai(context) ? "รายการยาถึงเวลากินแล้ว" : "medicine(s) due now");

        Notification.Builder b = new Notification.Builder(context, MedReminderHelper.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_pill)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .setContentIntent(pi);

        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(3000 + slot.hashCode(), b.build());
    }
}

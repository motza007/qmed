package com.pmdeveloper.qmed;

import java.util.ArrayList;
import java.util.List;

/**
 * Data models for QMed medications, time slots, and daily intake tracking.
 */
public final class MedModels {
    public static final String SLOT_MORNING = "MORNING";
    public static final String SLOT_NOON = "NOON";
    public static final String SLOT_EVENING = "EVENING";
    public static final String SLOT_BEDTIME = "BEDTIME";

    public static final String MEAL_BEFORE = "BEFORE";
    public static final String MEAL_AFTER = "AFTER";
    public static final String MEAL_WITH = "WITH";
    public static final String MEAL_ANY = "ANY";

    private MedModels() {}

    public static class MedItem {
        public String id;
        public String name;
        public String dosage;
        public String mealTiming;
        public List<String> slots = new ArrayList<>();
        public String warningNote;
        public String imagePath;
        public long createdAt;

        public MedItem() {}

        public MedItem(String id, String name, String dosage, String mealTiming,
                       List<String> slots, String warningNote, String imagePath, long createdAt) {
            this.id = id;
            this.name = name;
            this.dosage = dosage;
            this.mealTiming = mealTiming != null ? mealTiming : MEAL_AFTER;
            if (slots != null) this.slots.addAll(slots);
            this.warningNote = warningNote != null ? warningNote : "";
            this.imagePath = imagePath != null ? imagePath : "";
            this.createdAt = createdAt;
        }
    }
}

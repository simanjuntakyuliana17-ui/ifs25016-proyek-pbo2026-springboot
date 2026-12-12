package org.delcom.ifs25016springbootjournal.domain.entity;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Kategori suasana hati. Urutan enum dipakai sebagai urutan sumbu pada grafik
 * (paling positif di atas).
 */
public enum Mood {
    HAPPY, CALM, NEUTRAL, ANXIOUS, SAD, ANGRY;

    private static final Map<String, Mood> ALIASES = new HashMap<>();

    static {
        for (Mood m : values()) {
            ALIASES.put(m.name(), m);
        }
        alias(HAPPY, "BAHAGIA", "SENANG", "GEMBIRA", "JOY", "JOYFUL", "EXCITED");
        alias(CALM, "TENANG", "DAMAI", "RELAXED", "PEACEFUL");
        alias(NEUTRAL, "NETRAL", "BIASA", "OK", "OKAY");
        alias(ANXIOUS, "CEMAS", "GELISAH", "KHAWATIR", "ANXIETY", "WORRIED", "STRESSED");
        alias(SAD, "SEDIH", "MURUNG", "SORROW", "DEPRESSED", "LONELY");
        alias(ANGRY, "MARAH", "KESAL", "ANGER", "FRUSTRATED", "IRRITATED");
    }

    private static void alias(Mood mood, String... names) {
        for (String n : names) {
            ALIASES.put(n, mood);
        }
    }

    /** Skor suasana hati bawaan (1–5) bila AI tidak memberi skor. */
    public int defaultScore() {
        return switch (this) {
            case HAPPY -> 5;
            case CALM -> 4;
            case NEUTRAL -> 3;
            case ANXIOUS, SAD, ANGRY -> 2;
        };
    }

    /** Skor suasana hati pada skala lima tingkat (1–5). */
    public int score() {
        return switch (this) {
            case HAPPY -> 5;
            case CALM -> 4;
            case NEUTRAL -> 3;
            case ANXIOUS -> 2;
            case SAD, ANGRY -> 1;
        };
    }

    /** Benar bila suasana hati tergolong negatif. */
    public boolean isLow() {
        return switch (this) {
            case ANXIOUS, SAD, ANGRY -> true;
            case HAPPY, CALM, NEUTRAL -> false;
        };
    }

    /** Mengubah teks (termasuk sinonim Indonesia/Inggris) menjadi Mood; kosong bila tidak dikenal. */
    public static Optional<Mood> parse(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(ALIASES.get(raw.trim().toUpperCase(Locale.ROOT)));
    }
}
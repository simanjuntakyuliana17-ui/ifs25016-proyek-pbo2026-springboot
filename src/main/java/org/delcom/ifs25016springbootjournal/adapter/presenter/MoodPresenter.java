package org.delcom.ifs25016springbootjournal.adapter.presenter;

import org.delcom.ifs25016springbootjournal.domain.entity.Mood;

import java.util.Locale;

/** Teks dan kunci tampilan untuk setiap Mood (label Indonesia, emoji, nama kelas CSS). */
public final class MoodPresenter {

    private MoodPresenter() {
    }

    public static String label(Mood mood) {
        return switch (mood) {
            case HAPPY -> "Bahagia";
            case CALM -> "Tenang";
            case NEUTRAL -> "Netral";
            case ANXIOUS -> "Cemas";
            case SAD -> "Sedih";
            case ANGRY -> "Marah";
        };
    }

    public static String emoji(Mood mood) {
        return switch (mood) {
            case HAPPY -> "😊";
            case CALM -> "🌿";
            case NEUTRAL -> "😐";
            case ANXIOUS -> "😰";
            case SAD -> "😢";
            case ANGRY -> "😠";
        };
    }

    /** Kunci tema, juga nilai atribut {@code data-mood} pada halaman: "happy", "calm", dst. */
    public static String themeKey(Mood mood) {
        return mood == null ? "neutral" : mood.name().toLowerCase(Locale.ROOT);
    }

    /** Kelas CSS yang mengatur warna chip/kartu: "mood-happy". */
    public static String cssClass(Mood mood) {
        return "mood-" + themeKey(mood);
    }

    /** Kalimat singkat untuk sapaan di beranda. */
    public static String headline(Mood mood) {
        if (mood == null) {
            return "Belum ada suasana hati yang tercatat";
        }
        return switch (mood) {
            case HAPPY -> "Hari-harimu terasa cerah";
            case CALM -> "Kamu sedang tenang";
            case NEUTRAL -> "Suasana hatimu stabil";
            case ANXIOUS -> "Ada yang membuatmu gelisah";
            case SAD -> "Kamu sedang berat belakangan ini";
            case ANGRY -> "Ada yang sedang membuatmu kesal";
        };
    }
}

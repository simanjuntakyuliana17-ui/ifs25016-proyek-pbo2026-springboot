package org.delcom.ifs25016springbootjournal.domain.entity;

import java.util.Locale;
import java.util.Optional;

/** Kategori topik jurnal. Satu jurnal punya paling banyak satu kategori. */
public enum JournalCategory {
    PERSONAL("Pribadi", "🙂"),
    WORK("Kerja", "💼"),
    STUDY("Kuliah & Sekolah", "🎓"),
    FAMILY("Keluarga", "🏠"),
    RELATIONSHIP("Hubungan", "💞"),
    SOCIAL("Pertemanan", "🧑‍🤝‍🧑"),
    HEALTH("Kesehatan", "🩺"),
    FINANCE("Keuangan", "💰"),
    HOBBY("Hobi & Liburan", "🎨"),
    OTHER("Lainnya", "📝");

    private final String label;
    private final String emoji;

    JournalCategory(String label, String emoji) {
        this.label = label;
        this.emoji = emoji;
    }

    public String label() {
        return label;
    }

    public String emoji() {
        return emoji;
    }

    public static Optional<JournalCategory> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String key = raw.trim().toUpperCase(Locale.ROOT);
        for (JournalCategory c : values()) {
            if (c.name().equals(key) || c.label.toUpperCase(Locale.ROOT).equals(key)) {
                return Optional.of(c);
            }
        }
        return Optional.empty();
    }
}

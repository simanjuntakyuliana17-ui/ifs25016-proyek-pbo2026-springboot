package org.delcom.ifs25016springbootjournal.domain.entity;

import java.util.Locale;
import java.util.Optional;

/** Jenis isi Kotak P3K Emosional. */
public enum ComfortKind {
    QUOTE("Kata penyemangat", "💬"),
    MEMORY("Kenangan baik", "📸"),
    ACTIVITY("Aktivitas penenang", "🌿"),
    MUSIC("Lagu atau suara", "🎧"),
    PERSON("Orang yang bisa dihubungi", "🤝"),
    OTHER("Lainnya", "🎁");

    private final String label;
    private final String emoji;

    ComfortKind(String label, String emoji) {
        this.label = label;
        this.emoji = emoji;
    }

    public String label() {
        return label;
    }

    public String emoji() {
        return emoji;
    }

    public static Optional<ComfortKind> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String key = raw.trim().toUpperCase(Locale.ROOT);
        for (ComfortKind k : values()) {
            if (k.name().equals(key)) {
                return Optional.of(k);
            }
        }
        return Optional.empty();
    }
}

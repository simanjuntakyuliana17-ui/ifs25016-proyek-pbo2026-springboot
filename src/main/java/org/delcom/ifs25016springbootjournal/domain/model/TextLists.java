package org.delcom.ifs25016springbootjournal.domain.model;

import java.util.ArrayList;
import java.util.List;

/** Utilitas kecil untuk menyimpan daftar string sebagai satu kolom teks (dipisah baris baru). */
public final class TextLists {

    private TextLists() {
    }

    /** Memecah teks per baris; baris kosong dibuang. */
    public static List<String> split(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (String part : raw.split("\\R")) {
            String t = part.trim();
            if (!t.isEmpty()) {
                out.add(t);
            }
        }
        return out;
    }

    /** Menggabungkan daftar menjadi teks per baris; null bila daftar kosong. */
    public static String join(List<String> items) {
        if (items == null || items.isEmpty()) {
            return null;
        }
        List<String> clean = new ArrayList<>();
        for (String item : items) {
            if (item != null && !item.isBlank()) {
                clean.add(item.replaceAll("\\R", " ").trim());
            }
        }
        return clean.isEmpty() ? null : String.join("\n", clean);
    }
}

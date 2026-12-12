package org.delcom.ifs25016springbootjournal.domain.model;

import java.util.List;

/** Faktor pemicu yang umum dipilih pengguna. Pengguna juga boleh menambah pemicu sendiri. */
public final class Triggers {

    public static final List<String> PRESETS = List.of(
            "Kurang tidur", "Tugas & deadline", "Pekerjaan", "Ujian", "Keluarga", "Teman", "Pasangan",
            "Kesehatan", "Keuangan", "Cuaca", "Olahraga", "Makan", "Kafein", "Media sosial",
            "Perjalanan", "Kesepian", "Waktu luang", "Pencapaian");

    private Triggers() {
    }
}

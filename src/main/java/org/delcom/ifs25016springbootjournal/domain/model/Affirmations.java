package org.delcom.ifs25016springbootjournal.domain.model;

import org.delcom.ifs25016springbootjournal.domain.entity.Mood;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Kalimat penyemangat harian. Dipilih deterministik per tanggal agar tidak berubah tiap refresh. */
public final class Affirmations {

    private static final List<String> GENERAL = List.of(
            "Kamu tidak harus sempurna untuk layak beristirahat.",
            "Langkah kecil hari ini tetap sebuah kemajuan.",
            "Perasaanmu valid, apa pun bentuknya.",
            "Menulis adalah cara baik untuk mengenal dirimu sendiri.",
            "Satu hari yang berat bukan berarti seluruh hidupmu berat.",
            "Kamu sudah melewati banyak hari sulit. Hari ini pun bisa.",
            "Bernapas pelan dulu. Sisanya bisa menyusul.",
            "Cukup itu juga sebuah pencapaian.",
            "Kamu boleh meminta bantuan tanpa merasa lemah.",
            "Rawat dirimu seperti kamu merawat orang yang kamu sayangi.");

    private static final Map<Mood, List<String>> BY_MOOD = Map.of(
            Mood.HAPPY, List.of("Rayakan hal kecil ini, kamu pantas merasakannya.",
                    "Simpan perasaan ini; kamu bisa membacanya lagi di hari yang berat."),
            Mood.CALM, List.of("Ketenangan ini adalah modal. Catat apa yang membuatnya hadir."),
            Mood.NEUTRAL, List.of("Hari biasa pun punya ruang untuk satu hal yang kamu syukuri."),
            Mood.ANXIOUS, List.of("Satu hal pada satu waktu. Kamu tidak perlu menyelesaikan semuanya sekarang.",
                    "Pikiran yang ramai belum tentu kenyataan. Tarik napas dulu."),
            Mood.SAD, List.of("Tidak apa-apa merasa sedih. Kamu tidak sendirian.",
                    "Hari berat ini akan lewat, pelan-pelan."),
            Mood.ANGRY, List.of("Marahmu memberi tahu ada batas yang perlu dijaga. Beri dirimu jeda dulu."));

    private Affirmations() {
    }

    /** @param mood mood terbaru pengguna; null memakai kalimat umum */
    public static String forDay(LocalDate day, Mood mood) {
        List<String> pool = mood == null ? GENERAL : BY_MOOD.get(mood);
        int seed = day.getYear() * 366 + day.getDayOfYear();
        if (mood != null && seed % 3 == 0) {
            pool = GENERAL; // sesekali diselingi kalimat umum
        }
        return pool.get(Math.floorMod(seed, pool.size()));
    }
}

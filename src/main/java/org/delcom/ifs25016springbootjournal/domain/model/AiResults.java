package org.delcom.ifs25016springbootjournal.domain.model;

import org.delcom.ifs25016springbootjournal.domain.entity.Mood;

import java.time.LocalDate;
import java.util.List;

/** Value object hasil/masukan layanan AI. Murni data, tanpa ketergantungan framework. */
public final class AiResults {

    private AiResults() {
    }

    /**
     * Hasil deteksi mood satu jurnal. {@code score} 1 (sangat berat) sampai 5 (sangat baik),
     * {@code confidence} 0–100, {@code description} paragraf yang menjelaskan suasana hati,
     * {@code triggers} faktor pemicu yang terbaca dari teks.
     */
    public record MoodAnalysis(Mood mood, int score, int confidence, List<String> keywords, String description,
                               List<String> triggers) {
    }

    /** Saran reflektif (bukan diagnosis medis). {@code affirmation} satu kalimat penguat. */
    public record Reflection(String insight, List<String> questions, String smallStep, String affirmation) {
    }

    /** Analisis mood beserta refleksinya dari satu panggilan AI. */
    public record EntryInsight(MoodAnalysis analysis, Reflection reflection) {
    }

    /** Pesan penghiburan untuk Kotak P3K Emosional. */
    public record ComfortNote(String message, List<String> actions) {
    }

    /** Masukan ringkas satu jurnal untuk membuat ringkasan mingguan. */
    public record WeeklyEntryInput(LocalDate date, Mood mood, int score, List<String> keywords,
                                   List<String> triggers, String excerpt) {
    }

    /** Ringkasan mingguan dari AI. */
    public record WeeklyDigest(String summary, List<String> highlights, String advice) {
    }
}

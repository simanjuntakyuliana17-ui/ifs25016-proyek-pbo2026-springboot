package org.delcom.ifs25016springbootjournal.domain.port;

import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.exception.AiServiceException;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.ComfortNote;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.EntryInsight;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.Reflection;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.WeeklyDigest;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.WeeklyEntryInput;

import java.util.List;

/** Port layanan AI. Adapter HTTP (OpenAI-compatible) dan adapter lokal mengimplementasikannya. */
public interface IJournalAiService {

    /**
     * Membaca satu jurnal: mood, skor, pemicu, penjelasan suasana hati, sekaligus refleksinya.
     * Kedua hasil disimpan sehingga halaman tidak perlu memanggil AI lagi.
     */
    EntryInsight analyzeEntry(String title, String content) throws AiServiceException;

    /** Membuat ulang saran reflektif untuk jurnal yang mood-nya sudah terdeteksi. Bukan diagnosis medis. */
    Reflection reflect(String title, String content, Mood mood) throws AiServiceException;

    /** Pesan penghiburan pribadi untuk Kotak P3K Emosional. {@code recent} berisi cuplikan jurnal terbaru. */
    ComfortNote comfort(Mood feeling, String situation, List<String> recent) throws AiServiceException;

    /** Rangkuman kondisi emosional dari jurnal-jurnal dalam satu minggu. */
    WeeklyDigest summarizeWeek(List<WeeklyEntryInput> entries) throws AiServiceException;

    /** Nama penyedia untuk ditampilkan di UI, mis. "gpt-4o-mini" atau "Analisis lokal". */
    String providerName();

    /** true bila memakai layanan AI eksternal (jurnal dikirim ke luar aplikasi). */
    boolean isExternal();
}

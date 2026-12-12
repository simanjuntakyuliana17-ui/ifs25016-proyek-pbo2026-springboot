package org.delcom.ifs25016springbootjournal.usecase;

import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.exception.EntityNotFoundException;
import org.delcom.ifs25016springbootjournal.domain.exception.ValidationException;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.EntryInsight;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.MoodAnalysis;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.Reflection;
import org.delcom.ifs25016springbootjournal.domain.model.EntryMeta;
import org.delcom.ifs25016springbootjournal.domain.model.JournalQuery;
import org.delcom.ifs25016springbootjournal.domain.model.TextLists;
import org.delcom.ifs25016springbootjournal.domain.port.IJournalAiService;
import org.delcom.ifs25016springbootjournal.domain.repository.IJournalEntryRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * CRUD jurnal + analisis AI. Setiap metode menerima {@code userId} pemanggil dan hanya bekerja
 * pada jurnal milik user itu; jurnal milik orang lain diperlakukan seolah tidak ada.
 * Hasil analisis disimpan di database dan dipakai ulang selama isi jurnal tidak berubah.
 */
public class JournalUseCase {

    public static final int MAX_TITLE = 120;
    public static final int MIN_CONTENT = 10;
    public static final int MAX_CONTENT = 10_000;
    public static final int MAX_TAGS = 8;
    public static final int MAX_TAG_LENGTH = 30;
    public static final int MAX_TRIGGERS = 8;
    public static final int MAX_TRIGGER_LENGTH = 40;

    private final IJournalEntryRepository entries;
    private final IJournalAiService ai;
    private final Clock clock;

    public JournalUseCase(IJournalEntryRepository entries, IJournalAiService ai, Clock clock) {
        this.entries = entries;
        this.ai = ai;
        this.clock = clock;
    }

    public JournalEntry create(int userId, String title, String content, LocalDate date) {
        return create(userId, title, content, date, EntryMeta.EMPTY);
    }

    public JournalEntry create(int userId, String title, String content, LocalDate date, EntryMeta meta) {
        String cleanTitle = validateTitle(title);
        String cleanContent = validateContent(content);
        LocalDate day = validateDate(date);
        LocalDateTime now = LocalDateTime.now(clock);

        JournalEntry e = new JournalEntry();
        e.setUserId(userId);
        e.setTitle(cleanTitle);
        e.setContent(cleanContent);
        e.setEntryDate(day);
        applyMeta(e, meta);
        e.setCreatedAt(now);
        e.setUpdatedAt(now);
        return entries.save(e);
    }

    public JournalEntry update(int userId, int entryId, String title, String content, LocalDate date) {
        JournalEntry current = getOwned(userId, entryId);
        return update(userId, entryId, title, content, date,
                new EntryMeta(current.getCategory(), current.tagList(), current.triggerList()));
    }

    public JournalEntry update(int userId, int entryId, String title, String content, LocalDate date, EntryMeta meta) {
        JournalEntry e = getOwned(userId, entryId);
        String cleanTitle = validateTitle(title);
        String cleanContent = validateContent(content);
        LocalDate day = validateDate(date);

        boolean textChanged = !cleanTitle.equals(e.getTitle()) || !cleanContent.equals(e.getContent());
        e.setTitle(cleanTitle);
        e.setContent(cleanContent);
        e.setEntryDate(day);
        applyMeta(e, meta);
        e.setUpdatedAt(LocalDateTime.now(clock));
        if (textChanged) {
            e.clearAnalysis(); // analisis lama sudah tidak sesuai dengan isi baru
        }
        return entries.save(e);
    }

    public void delete(int userId, int entryId) {
        JournalEntry e = getOwned(userId, entryId);
        entries.deleteById(e.getId());
    }

    public JournalEntry get(int userId, int entryId) {
        return getOwned(userId, entryId);
    }

    public List<JournalEntry> list(JournalQuery query) {
        return entries.search(query);
    }

    public long count(JournalQuery query) {
        return entries.count(query);
    }

    /** Jurnal pada rentang tanggal (inklusif) milik user, urut naik. */
    public List<JournalEntry> range(int userId, LocalDate from, LocalDate to) {
        return entries.findByUserAndDateRange(userId, from, to);
    }

    /** Mood dari jurnal ter-analisis terbaru; dipakai untuk menentukan tema warna aplikasi. */
    public Optional<Mood> latestMood(int userId) {
        return entries.search(JournalQuery.forUser(userId).withPage(20, 0)).stream()
                .filter(JournalEntry::isAnalyzed)
                .map(JournalEntry::getMood)
                .findFirst();
    }

    /**
     * Membaca jurnal: mood, skor, pemicu, penjelasan, dan refleksi sekaligus. Bila sudah pernah
     * dianalisis dan isi tidak berubah, hasil tersimpan dipakai ulang tanpa memanggil AI (kecuali {@code force}).
     */
    public JournalEntry analyze(int userId, int entryId, boolean force) {
        JournalEntry e = getOwned(userId, entryId);
        String hash = Hashing.sha256(e.getTitle() + "\n" + e.getContent());
        if (!force && e.isAnalyzed() && hash.equals(e.getContentHash())) {
            return e;
        }
        EntryInsight insight = ai.analyzeEntry(e.getTitle(), e.getContent());
        MoodAnalysis result = insight.analysis();
        e.setMood(result.mood());
        e.setMoodScore(clampScore(result.score()));
        e.setMoodConfidence(clamp(result.confidence()));
        e.setMoodKeywords(TextLists.join(result.keywords()));
        e.setMoodReason(result.description());
        e.setAiTriggers(TextLists.join(result.triggers()));
        e.setContentHash(hash);
        e.setAnalyzedAt(LocalDateTime.now(clock));
        storeReflection(e, insight.reflection());
        return entries.save(e);
    }

    /** Membuat ulang saran reflektif; menganalisis mood lebih dulu bila belum ada. Hasil di-cache. */
    public JournalEntry reflect(int userId, int entryId, boolean force) {
        JournalEntry e = analyze(userId, entryId, false);
        if (!force && e.hasReflection()) {
            return e;
        }
        storeReflection(e, ai.reflect(e.getTitle(), e.getContent(), e.getMood()));
        return entries.save(e);
    }

    /** Semua tag yang pernah dipakai pengguna, yang paling sering dipakai lebih dulu. */
    public List<String> allTags(int userId) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        Map<String, String> display = new LinkedHashMap<>();
        for (JournalEntry e : entries.findByUserAndDateRange(userId, IJournalEntryRepository.EARLIEST,
                IJournalEntryRepository.LATEST)) {
            for (String tag : e.tagList()) {
                String key = tag.toLowerCase(Locale.ROOT);
                counts.merge(key, 1, Integer::sum);
                display.putIfAbsent(key, tag);
            }
        }
        List<String> keys = new ArrayList<>(counts.keySet());
        keys.sort((x, y) -> counts.get(y) - counts.get(x) != 0 ? counts.get(y) - counts.get(x) : x.compareTo(y));
        List<String> out = new ArrayList<>();
        keys.forEach(k -> out.add(display.get(k)));
        return out;
    }

    private static void storeReflection(JournalEntry e, Reflection r) {
        e.setReflection(r.insight());
        e.setReflectionQuestions(TextLists.join(r.questions()));
        e.setReflectionStep(r.smallStep());
        e.setReflectionAffirmation(r.affirmation());
        e.setReflectedAt(e.getAnalyzedAt() != null ? e.getAnalyzedAt() : LocalDateTime.now());
    }

    private void applyMeta(JournalEntry e, EntryMeta meta) {
        EntryMeta m = meta == null ? EntryMeta.EMPTY : meta;
        e.setCategory(m.category());
        e.setTags(TextLists.join(normalize(m.tags(), MAX_TAGS, MAX_TAG_LENGTH, "Tag", true)));
        e.setTriggers(TextLists.join(normalize(m.triggers(), MAX_TRIGGERS, MAX_TRIGGER_LENGTH, "Pemicu", false)));
    }

    /** Merapikan daftar isian pengguna: trim, buang '#', buang duplikat, batasi jumlah dan panjang. */
    static List<String> normalize(List<String> raw, int maxItems, int maxLength, String label, boolean stripHash) {
        Map<String, String> unique = new LinkedHashMap<>();
        for (String item : raw) {
            String t = item == null ? "" : item.replaceAll("\\s+", " ").trim();
            if (stripHash) {
                t = t.replaceFirst("^#+", "").trim();
            }
            if (t.isEmpty()) {
                continue;
            }
            if (t.length() > maxLength) {
                throw new ValidationException(label + " maksimal " + maxLength + " karakter: \"" + t + "\".");
            }
            unique.putIfAbsent(t.toLowerCase(Locale.ROOT), t);
        }
        if (unique.size() > maxItems) {
            throw new ValidationException(label + " maksimal " + maxItems + " buah.");
        }
        return new ArrayList<>(unique.values());
    }

    private JournalEntry getOwned(int userId, int entryId) {
        return entries.findById(entryId)
                .filter(e -> e.getUserId() != null && e.getUserId() == userId)
                .orElseThrow(() -> new EntityNotFoundException("Jurnal tidak ditemukan."));
    }

    private String validateTitle(String title) {
        String t = title == null ? "" : title.trim();
        if (t.isEmpty()) {
            throw new ValidationException("Judul wajib diisi.");
        }
        if (t.length() > MAX_TITLE) {
            throw new ValidationException("Judul maksimal " + MAX_TITLE + " karakter.");
        }
        return t;
    }

    private String validateContent(String content) {
        String c = content == null ? "" : content.trim();
        if (c.length() < MIN_CONTENT) {
            throw new ValidationException("Isi jurnal minimal " + MIN_CONTENT + " karakter.");
        }
        if (c.length() > MAX_CONTENT) {
            throw new ValidationException("Isi jurnal maksimal " + MAX_CONTENT + " karakter.");
        }
        return c;
    }

    private LocalDate validateDate(LocalDate date) {
        if (date == null) {
            throw new ValidationException("Tanggal wajib diisi.");
        }
        if (date.isAfter(LocalDate.now(clock))) {
            throw new ValidationException("Tanggal tidak boleh di masa depan.");
        }
        return date;
    }

    private static int clampScore(int v) {
        return Math.max(1, Math.min(5, v));
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(100, v));
    }
}

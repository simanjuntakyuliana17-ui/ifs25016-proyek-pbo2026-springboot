package org.delcom.ifs25016springbootjournal.usecase;

import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.entity.MoodSummary;
import org.delcom.ifs25016springbootjournal.domain.exception.ValidationException;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.WeeklyDigest;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.WeeklyEntryInput;
import org.delcom.ifs25016springbootjournal.domain.model.TextLists;
import org.delcom.ifs25016springbootjournal.domain.port.IJournalAiService;
import org.delcom.ifs25016springbootjournal.domain.repository.IJournalEntryRepository;
import org.delcom.ifs25016springbootjournal.domain.repository.IMoodSummaryRepository;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Rangkuman emosional mingguan (Senin–Minggu), di-cache per pengguna per minggu. */
public class WeeklySummaryUseCase {

    private static final int EXCERPT_LENGTH = 320;

    private final IJournalEntryRepository entries;
    private final IMoodSummaryRepository summaries;
    private final JournalUseCase journals;
    private final IJournalAiService ai;
    private final Clock clock;

    public WeeklySummaryUseCase(IJournalEntryRepository entries, IMoodSummaryRepository summaries,
                                JournalUseCase journals, IJournalAiService ai, Clock clock) {
        this.entries = entries;
        this.summaries = summaries;
        this.journals = journals;
        this.ai = ai;
        this.clock = clock;
    }

    public static LocalDate weekStart(LocalDate anyDay) {
        return anyDay.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    public LocalDate currentWeekStart() {
        return weekStart(LocalDate.now(clock));
    }

    public Optional<MoodSummary> find(int userId, LocalDate anyDayInWeek) {
        return summaries.findByUserAndWeekStart(userId, weekStart(anyDayInWeek));
    }

    /**
     * Membuat (atau memakai ulang) ringkasan minggu yang memuat {@code anyDayInWeek}.
     * Jurnal yang belum dianalisis dianalisis dulu. Bila isi minggu itu tidak berubah sejak
     * ringkasan terakhir dibuat, ringkasan tersimpan dikembalikan tanpa memanggil AI.
     */
    public MoodSummary generate(int userId, LocalDate anyDayInWeek, boolean force) {
        LocalDate start = weekStart(anyDayInWeek);
        LocalDate end = start.plusDays(6);

        List<JournalEntry> weekEntries = entries.findByUserAndDateRange(userId, start, end);
        if (weekEntries.isEmpty()) {
            throw new ValidationException("Belum ada jurnal pada minggu ini.");
        }

        List<JournalEntry> analyzed = new ArrayList<>();
        for (JournalEntry e : weekEntries) {
            analyzed.add(e.isAnalyzed() ? e : journals.analyze(userId, e.getId(), false));
        }
        analyzed.sort(Comparator.comparing(JournalEntry::getEntryDate).thenComparing(JournalEntry::getId));

        String sourceHash = sourceHash(analyzed);
        MoodSummary existing = summaries.findByUserAndWeekStart(userId, start).orElse(null);
        if (!force && existing != null && sourceHash.equals(existing.getSourceHash())) {
            return existing;
        }

        Map<Mood, Long> counts = countMoods(analyzed);
        WeeklyDigest digest = ai.summarizeWeek(toInputs(analyzed));

        MoodSummary s = existing != null ? existing : new MoodSummary();
        s.setUserId(userId);
        s.setWeekStart(start);
        s.setWeekEnd(end);
        s.setEntryCount(analyzed.size());
        s.setMoodCounts(MoodSummary.encodeCounts(counts));
        s.setDominantMood(dominant(counts, analyzed));
        s.setSummary(digest.summary());
        s.setHighlights(TextLists.join(digest.highlights()));
        s.setAdvice(digest.advice());
        s.setSourceHash(sourceHash);
        s.setCreatedAt(LocalDateTime.now(clock));
        return summaries.save(s);
    }

    private static Map<Mood, Long> countMoods(List<JournalEntry> list) {
        Map<Mood, Long> counts = new EnumMap<>(Mood.class);
        for (JournalEntry e : list) {
            counts.merge(e.getMood(), 1L, Long::sum);
        }
        return counts;
    }

    /** Mood terbanyak; bila seri, mood dari jurnal paling baru di antara yang seri. */
    private static Mood dominant(Map<Mood, Long> counts, List<JournalEntry> sortedAsc) {
        long max = counts.values().stream().mapToLong(Long::longValue).max().orElse(0);
        // Bila seri, mood dari jurnal yang paling baru yang menang.
        return sortedAsc.reversed().stream()
                .map(JournalEntry::getMood)
                .filter(m -> counts.get(m) == max)
                .findFirst()
                .orElse(Mood.NEUTRAL);
    }

    private static List<WeeklyEntryInput> toInputs(List<JournalEntry> list) {
        List<WeeklyEntryInput> out = new ArrayList<>();
        for (JournalEntry e : list) {
            String text = e.getContent();
            String excerpt = text.length() > EXCERPT_LENGTH ? text.substring(0, EXCERPT_LENGTH) + "…" : text;
            out.add(new WeeklyEntryInput(e.getEntryDate(), e.getMood(), e.scoreOrNull(), e.keywordList(),
                    e.allTriggers(), excerpt));
        }
        return out;
    }

    private static String sourceHash(List<JournalEntry> sortedAsc) {
        StringBuilder sb = new StringBuilder();
        for (JournalEntry e : sortedAsc) {
            sb.append(e.getId()).append(':').append(e.getContentHash()).append(':').append(e.getMood()).append(';');
        }
        return Hashing.sha256(sb.toString());
    }
}

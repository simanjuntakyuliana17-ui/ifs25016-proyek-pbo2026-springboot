package org.delcom.ifs25016springbootjournal.usecase;

import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.MoodTrend;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.PixelDay;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.TrendPoint;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.YearPixels;
import org.delcom.ifs25016springbootjournal.domain.model.StreakCalculator;
import org.delcom.ifs25016springbootjournal.domain.repository.IJournalEntryRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Pandangan mood dari waktu ke waktu: grafik tren skor (7/30/90 hari) dan Year in Pixels.
 * Seluruhnya diturunkan dari jurnal ter-analisis milik satu pengguna; tidak ada data baru yang disimpan.
 */
public class MoodHistoryUseCase {

    /** Rentang yang ditawarkan di grafik tren. */
    public static final List<Integer> TREND_RANGES = List.of(7, 30, 90);
    public static final int MAX_TREND_DAYS = 365;

    private final IJournalEntryRepository entries;
    private final Clock clock;

    public MoodHistoryUseCase(IJournalEntryRepository entries, Clock clock) {
        this.entries = entries;
        this.clock = clock;
    }

    /** Tren {@code days} hari terakhir (dibatasi 1..{@link #MAX_TREND_DAYS}) sampai hari ini. */
    public MoodTrend trend(int userId, int days) {
        int span = Math.max(1, Math.min(days, MAX_TREND_DAYS));
        LocalDate to = LocalDate.now(clock);
        LocalDate from = to.minusDays(span - 1L);

        List<JournalEntry> current = analyzed(entries.findByUserAndDateRange(userId, from, to));
        List<JournalEntry> previous = analyzed(
                entries.findByUserAndDateRange(userId, from.minusDays(span), from.minusDays(1)));

        List<TrendPoint> points = dailyPoints(current);
        // Seri: yang paling baru menang agar hasilnya tidak bergantung urutan data.
        TrendPoint best = points.stream()
                .max(Comparator.comparingDouble(TrendPoint::averageScore).thenComparing(TrendPoint::date))
                .orElse(null);
        TrendPoint worst = points.stream()
                .min(Comparator.comparingDouble(TrendPoint::averageScore)
                        .thenComparing(TrendPoint::date, Comparator.reverseOrder()))
                .orElse(null);

        return new MoodTrend(span, from, to, points, current.size(), average(current),
                previous.size(), average(previous), best, worst);
    }

    /**
     * Mood setiap hari sepanjang {@code year}. Tahun dibatasi antara tahun jurnal pertama dan tahun
     * berjalan, jadi pemanggil boleh mengirim tahun berapa pun.
     */
    public YearPixels yearInPixels(int userId, int year) {
        LocalDate today = LocalDate.now(clock);
        int latest = today.getYear();
        int earliest = entries.findEntryDates(userId, IJournalEntryRepository.EARLIEST).stream()
                .mapToInt(LocalDate::getYear).min().orElse(latest);
        int shown = Math.max(earliest, Math.min(year, latest));

        LocalDate from = LocalDate.of(shown, 1, 1);
        LocalDate to = LocalDate.of(shown, 12, 31);
        Map<LocalDate, List<JournalEntry>> byDay = new HashMap<>();
        for (JournalEntry e : entries.findByUserAndDateRange(userId, from, to)) {
            byDay.computeIfAbsent(e.getEntryDate(), d -> new ArrayList<>()).add(e);
        }

        List<PixelDay> days = new ArrayList<>();
        List<LocalDate> writtenDates = new ArrayList<>();
        Map<Mood, Long> moodCounts = new EnumMap<>(Mood.class);
        int analyzedDays = 0;
        for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
            List<JournalEntry> day = byDay.getOrDefault(date, List.of());
            Mood mood = lastMood(day);
            if (!day.isEmpty()) {
                writtenDates.add(date);
            }
            if (mood != null) {
                moodCounts.merge(mood, 1L, Long::sum);
                analyzedDays++;
            }
            days.add(new PixelDay(date, mood, day.size(), date.isAfter(today)));
        }
        return new YearPixels(shown, earliest, latest, days, moodCounts, writtenDates.size(), analyzedDays,
                StreakCalculator.longest(writtenDates));
    }

    private static List<JournalEntry> analyzed(List<JournalEntry> all) {
        return all.stream().filter(JournalEntry::isAnalyzed).toList();
    }

    /** Satu titik per hari; {@code analyzed} sudah urut naik berdasarkan tanggal lalu id. */
    private static List<TrendPoint> dailyPoints(List<JournalEntry> analyzed) {
        Map<LocalDate, List<JournalEntry>> byDay = new TreeMap<>();
        for (JournalEntry e : analyzed) {
            byDay.computeIfAbsent(e.getEntryDate(), d -> new ArrayList<>()).add(e);
        }
        List<TrendPoint> points = new ArrayList<>();
        byDay.forEach((date, day) -> points.add(new TrendPoint(date, average(day), day.size(), lastMood(day))));
        return points;
    }

    private static double average(List<JournalEntry> analyzed) {
        return analyzed.stream().mapToInt(e -> e.getMood().score()).average().orElse(0.0);
    }

    /** Mood jurnal ter-analisis terakhir pada satu hari (input berurutan menurut id naik); null bila tidak ada. */
    private static Mood lastMood(List<JournalEntry> day) {
        Mood mood = null;
        for (JournalEntry e : day) {
            if (e.isAnalyzed()) {
                mood = e.getMood();
            }
        }
        return mood;
    }
}

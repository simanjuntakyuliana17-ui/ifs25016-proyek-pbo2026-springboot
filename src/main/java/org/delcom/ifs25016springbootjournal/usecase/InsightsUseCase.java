package org.delcom.ifs25016springbootjournal.usecase;

import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.CategoryStat;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.PixelDay;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.StreakInfo;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.TrendPoint;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.TrendReport;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.TriggerStat;
import org.delcom.ifs25016springbootjournal.domain.repository.IJournalEntryRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Wawasan dari jurnal: tren mood, pemicu, kategori, streak, dan Year in Pixels. Hanya membaca data milik pemanggil. */
public class InsightsUseCase {

    private final IJournalEntryRepository entries;
    private final Clock clock;

    public InsightsUseCase(IJournalEntryRepository entries, Clock clock) {
        this.entries = entries;
        this.clock = clock;
    }

    /** Tren {@code days} hari terakhir (termasuk hari ini) dibandingkan dengan periode sebelumnya. */
    public TrendReport trend(int userId, int days) {
        int span = Math.max(1, Math.min(days, 366));
        LocalDate today = LocalDate.now(clock);
        LocalDate from = today.minusDays(span - 1L);
        List<JournalEntry> current = analyzed(entries.findByUserAndDateRange(userId, from, today));
        List<JournalEntry> previous = analyzed(entries.findByUserAndDateRange(userId,
                from.minusDays(span), from.minusDays(1)));

        Map<LocalDate, List<Integer>> byDay = new TreeMap<>();
        Map<Mood, Long> moodCounts = new EnumMap<>(Mood.class);
        double[] weekdaySum = new double[7];
        int[] weekdayCount = new int[7];
        for (JournalEntry e : current) {
            int score = e.scoreOrNull();
            byDay.computeIfAbsent(e.getEntryDate(), k -> new ArrayList<>()).add(score);
            moodCounts.merge(e.getMood(), 1L, Long::sum);
            int idx = e.getEntryDate().getDayOfWeek().getValue() - 1;
            weekdaySum[idx] += score;
            weekdayCount[idx]++;
        }
        List<TrendPoint> points = new ArrayList<>();
        LocalDate best = null;
        LocalDate hardest = null;
        double bestAvg = -1;
        double hardAvg = 99;
        for (LocalDate d = from; !d.isAfter(today); d = d.plusDays(1)) {
            List<Integer> scores = byDay.get(d);
            if (scores == null) {
                points.add(new TrendPoint(d, null, 0));
                continue;
            }
            double avg = scores.stream().mapToInt(Integer::intValue).average().orElse(0);
            points.add(new TrendPoint(d, avg, scores.size()));
            if (avg > bestAvg) {
                bestAvg = avg;
                best = d;
            }
            if (avg < hardAvg) {
                hardAvg = avg;
                hardest = d;
            }
        }
        if (best != null && best.equals(hardest)) {
            hardest = null;
        }
        Double average = current.isEmpty() ? null : mean(current);
        Double delta = (current.isEmpty() || previous.isEmpty()) ? null : mean(current) - mean(previous);
        List<Double> weekday = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            weekday.add(weekdayCount[i] == 0 ? null : weekdaySum[i] / weekdayCount[i]);
        }
        return new TrendReport(span, points, average, delta, best, hardest, weekday, moodCounts, current.size());
    }

    /** Faktor pemicu (pilihan pengguna + terdeteksi AI) beserta rata-rata skor di hari-hari itu. */
    public List<TriggerStat> triggers(int userId, int days) {
        LocalDate today = LocalDate.now(clock);
        List<JournalEntry> list = analyzed(entries.findByUserAndDateRange(userId, today.minusDays(Math.max(1, days) - 1L), today));
        Map<String, double[]> sums = new LinkedHashMap<>();
        Map<String, String> names = new LinkedHashMap<>();
        Map<String, Map<Mood, Integer>> moods = new LinkedHashMap<>();
        for (JournalEntry e : list) {
            for (String t : e.allTriggers()) {
                String key = t.toLowerCase(Locale.ROOT);
                names.putIfAbsent(key, t);
                double[] acc = sums.computeIfAbsent(key, k -> new double[2]);
                acc[0]++;
                acc[1] += e.scoreOrNull();
                moods.computeIfAbsent(key, k -> new EnumMap<>(Mood.class)).merge(e.getMood(), 1, Integer::sum);
            }
        }
        List<TriggerStat> out = new ArrayList<>();
        sums.forEach((key, acc) -> {
            Mood dominant = moods.get(key).entrySet().stream()
                    .max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(Mood.NEUTRAL);
            out.add(new TriggerStat(names.get(key), (int) acc[0], acc[1] / acc[0], dominant));
        });
        out.sort((a, b) -> b.count() != a.count() ? b.count() - a.count() : a.trigger().compareToIgnoreCase(b.trigger()));
        return out;
    }

    public List<CategoryStat> categories(int userId, int days) {
        LocalDate today = LocalDate.now(clock);
        List<JournalEntry> list = analyzed(entries.findByUserAndDateRange(userId, today.minusDays(Math.max(1, days) - 1L), today));
        Map<String, double[]> sums = new LinkedHashMap<>();
        for (JournalEntry e : list) {
            if (e.getCategory() == null) {
                continue;
            }
            double[] acc = sums.computeIfAbsent(e.getCategory().emoji() + " " + e.getCategory().label(), k -> new double[2]);
            acc[0]++;
            acc[1] += e.scoreOrNull();
        }
        List<CategoryStat> out = new ArrayList<>();
        sums.forEach((label, acc) -> out.add(new CategoryStat(label, (int) acc[0], acc[1] / acc[0])));
        out.sort((a, b) -> b.count() - a.count());
        return out;
    }

    /** Streak menulis: hari berturut-turut yang punya jurnal. Streak tetap hidup bila hari ini belum menulis tapi kemarin sudah. */
    public StreakInfo streak(int userId) {
        LocalDate today = LocalDate.now(clock);
        Set<LocalDate> days = new HashSet<>();
        entries.findByUserAndDateRange(userId, IJournalEntryRepository.EARLIEST, today)
                .forEach(e -> days.add(e.getEntryDate()));
        boolean wroteToday = days.contains(today);
        LocalDate cursor = wroteToday ? today : today.minusDays(1);
        int current = 0;
        while (days.contains(cursor)) {
            current++;
            cursor = cursor.minusDays(1);
        }
        List<LocalDate> sorted = new ArrayList<>(days);
        sorted.sort(null);
        int longest = 0;
        int run = 0;
        LocalDate prev = null;
        for (LocalDate d : sorted) {
            run = (prev != null && prev.plusDays(1).equals(d)) ? run + 1 : 1;
            longest = Math.max(longest, run);
            prev = d;
        }
        List<Boolean> last7 = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            last7.add(days.contains(today.minusDays(i)));
        }
        return new StreakInfo(current, longest, wroteToday, days.size(), last7);
    }

    /** Satu piksel per hari yang punya jurnal pada tahun {@code year}; mood diambil dari jurnal ter-analisis. */
    public Map<LocalDate, PixelDay> yearPixels(int userId, int year) {
        Map<LocalDate, List<JournalEntry>> byDay = new TreeMap<>();
        for (JournalEntry e : entries.findByUserAndDateRange(userId, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31))) {
            if (e.isAnalyzed()) {
                byDay.computeIfAbsent(e.getEntryDate(), k -> new ArrayList<>()).add(e);
            }
        }
        Map<LocalDate, PixelDay> out = new LinkedHashMap<>();
        byDay.forEach((date, list) -> {
            Map<Mood, Integer> counts = new EnumMap<>(Mood.class);
            list.forEach(e -> counts.merge(e.getMood(), 1, Integer::sum));
            Mood mood = list.get(list.size() - 1).getMood();
            int top = 0;
            for (Map.Entry<Mood, Integer> c : counts.entrySet()) {
                if (c.getValue() > top) {
                    top = c.getValue();
                    mood = c.getKey();
                }
            }
            out.put(date, new PixelDay(date, mood, mean(list), list.size()));
        });
        return out;
    }

    private static List<JournalEntry> analyzed(List<JournalEntry> all) {
        List<JournalEntry> out = new ArrayList<>();
        for (JournalEntry e : all) {
            if (e.isAnalyzed()) {
                out.add(e);
            }
        }
        return out;
    }

    private static double mean(List<JournalEntry> list) {
        return list.stream().mapToInt(JournalEntry::scoreOrNull).average().orElse(0);
    }
}

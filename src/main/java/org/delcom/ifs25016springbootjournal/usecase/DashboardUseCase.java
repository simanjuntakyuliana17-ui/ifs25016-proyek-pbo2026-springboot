package org.delcom.ifs25016springbootjournal.usecase;

import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.model.JournalQuery;
import org.delcom.ifs25016springbootjournal.domain.model.ViewModels.DashboardData;
import org.delcom.ifs25016springbootjournal.domain.model.ViewModels.DayMood;
import org.delcom.ifs25016springbootjournal.domain.repository.IJournalEntryRepository;
import org.delcom.ifs25016springbootjournal.domain.repository.IMoodSummaryRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Statistik untuk halaman beranda. */
public class DashboardUseCase {

    public static final int TIMELINE_DAYS = 14;
    public static final int DISTRIBUTION_DAYS = 30;

    private final IJournalEntryRepository entries;
    private final IMoodSummaryRepository summaries;
    private final Clock clock;

    public DashboardUseCase(IJournalEntryRepository entries, IMoodSummaryRepository summaries, Clock clock) {
        this.entries = entries;
        this.summaries = summaries;
        this.clock = clock;
    }

    public DashboardData load(int userId) {
        LocalDate today = LocalDate.now(clock);
        LocalDate weekStart = WeeklySummaryUseCase.weekStart(today);

        long total = entries.countByUser(userId);
        long thisWeek = entries.findByUserAndDateRange(userId, weekStart, today).size();

        Map<Mood, Long> distribution = new EnumMap<>(Mood.class);
        distribution.putAll(entries.moodDistribution(userId, today.minusDays(DISTRIBUTION_DAYS - 1L), today));

        List<JournalEntry> latest = entries.search(JournalQuery.forUser(userId).withPage(20, 0));
        Mood current = latest.stream().filter(JournalEntry::isAnalyzed).map(JournalEntry::getMood).findFirst().orElse(null);
        List<JournalEntry> recent = latest.size() > 5 ? new ArrayList<>(latest.subList(0, 5)) : latest;

        return new DashboardData(
                total,
                thisWeek,
                streak(userId, today),
                current,
                dominantOf(distribution),
                distribution,
                timeline(userId, today),
                recent,
                summaries.findLatestByUser(userId).orElse(null));
    }

    private List<DayMood> timeline(int userId, LocalDate today) {
        LocalDate from = today.minusDays(TIMELINE_DAYS - 1L);
        Map<LocalDate, Mood> lastPerDay = new java.util.TreeMap<>();
        for (JournalEntry e : entries.findByUserAndDateRange(userId, from, today)) {
            if (e.isAnalyzed()) {
                lastPerDay.put(e.getEntryDate(), e.getMood()); // urut naik, jadi yang terakhir menang
            }
        }
        List<DayMood> out = new ArrayList<>();
        lastPerDay.forEach((d, m) -> out.add(new DayMood(d, m)));
        return out;
    }

    private int streak(int userId, LocalDate today) {
        Set<LocalDate> dates = new HashSet<>(entries.findEntryDates(userId, today.minusDays(365)));
        LocalDate cursor = dates.contains(today) ? today : today.minusDays(1);
        int days = 0;
        while (dates.contains(cursor)) {
            days++;
            cursor = cursor.minusDays(1);
        }
        return days;
    }

    static Mood dominantOf(Map<Mood, Long> distribution) {
        Mood best = null;
        long bestCount = 0;
        for (Mood m : Mood.values()) {
            long c = distribution.getOrDefault(m, 0L);
            if (c > bestCount) {
                best = m;
                bestCount = c;
            }
        }
        return best;
    }
}

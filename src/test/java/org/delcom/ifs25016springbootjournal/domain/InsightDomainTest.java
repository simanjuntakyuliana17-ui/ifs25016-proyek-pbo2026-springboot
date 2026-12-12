package org.delcom.ifs25016springbootjournal.domain;

import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.entity.StreakBadge;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.BadgeStatus;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.Direction;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.MoodTrend;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.PixelDay;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.Reminder;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.StreakStats;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.TrendPoint;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.YearPixels;
import org.delcom.ifs25016springbootjournal.domain.model.StreakCalculator;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InsightDomainTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 8);

    // ---------------- Mood ----------------

    @Test
    void moodScoresFollowTheFivePointScale() {
        assertEquals(5, Mood.HAPPY.score());
        assertEquals(4, Mood.CALM.score());
        assertEquals(3, Mood.NEUTRAL.score());
        assertEquals(2, Mood.ANXIOUS.score());
        assertEquals(1, Mood.SAD.score());
        assertEquals(1, Mood.ANGRY.score());
    }

    @Test
    void onlyAnxiousSadAndAngryAreLowMoods() {
        assertTrue(Mood.ANXIOUS.isLow());
        assertTrue(Mood.SAD.isLow());
        assertTrue(Mood.ANGRY.isLow());
        assertFalse(Mood.NEUTRAL.isLow());
        assertFalse(Mood.CALM.isLow());
        assertFalse(Mood.HAPPY.isLow());
    }

    // ---------------- StreakBadge ----------------

    @Test
    void badgesAreOrderedByDaysAndHaveTitles() {
        int previous = 0;
        for (StreakBadge badge : StreakBadge.values()) {
            assertTrue(badge.days() > previous, badge + " harus lebih panjang dari lencana sebelumnya");
            assertFalse(badge.title().isBlank());
            previous = badge.days();
        }
        assertEquals(3, StreakBadge.SPARK.days());
        assertEquals("Percikan", StreakBadge.SPARK.title());
        assertEquals(365, StreakBadge.YEAR.days());
    }

    @Test
    void nextBadgeIsTheFirstThresholdAboveTheStreak() {
        assertEquals(StreakBadge.SPARK, StreakBadge.nextAfter(0).orElseThrow());
        assertEquals(StreakBadge.SPARK, StreakBadge.nextAfter(2).orElseThrow());
        assertEquals(StreakBadge.WEEK, StreakBadge.nextAfter(3).orElseThrow());
        assertEquals(StreakBadge.YEAR, StreakBadge.nextAfter(364).orElseThrow());
        assertTrue(StreakBadge.nextAfter(365).isEmpty());
        assertTrue(StreakBadge.nextAfter(1000).isEmpty());
    }

    // ---------------- StreakCalculator ----------------

    private static LocalDate daysAgo(int n) {
        return TODAY.minusDays(n);
    }

    @Test
    void currentStreakIsZeroWithoutEntries() {
        assertEquals(0, StreakCalculator.current(List.of(), TODAY));
    }

    @Test
    void currentStreakCountsBackFromToday() {
        assertEquals(1, StreakCalculator.current(List.of(TODAY), TODAY));
        assertEquals(3, StreakCalculator.current(List.of(daysAgo(2), daysAgo(0), daysAgo(1)), TODAY));
    }

    @Test
    void currentStreakStaysAliveWhenOnlyYesterdayIsWritten() {
        assertEquals(1, StreakCalculator.current(List.of(daysAgo(1)), TODAY));
        assertEquals(2, StreakCalculator.current(List.of(daysAgo(1), daysAgo(2)), TODAY));
    }

    @Test
    void currentStreakIsZeroWhenLastEntryIsOlderThanYesterday() {
        assertEquals(0, StreakCalculator.current(List.of(daysAgo(2), daysAgo(3)), TODAY));
    }

    @Test
    void currentStreakStopsAtTheFirstGapAndIgnoresDuplicates() {
        assertEquals(2, StreakCalculator.current(
                List.of(daysAgo(0), daysAgo(0), daysAgo(1), daysAgo(3), daysAgo(4)), TODAY));
    }

    @Test
    void longestStreakHandlesEmptySingleAndRuns() {
        assertEquals(0, StreakCalculator.longest(List.of()));
        assertEquals(1, StreakCalculator.longest(List.of(TODAY)));
        assertEquals(4, StreakCalculator.longest(List.of(daysAgo(3), daysAgo(2), daysAgo(1), daysAgo(0))));
    }

    @Test
    void longestStreakPicksTheBiggestRunRegardlessOfOrderOrDuplicates() {
        List<LocalDate> dates = List.of(daysAgo(0), daysAgo(1), daysAgo(10), daysAgo(11), daysAgo(12),
                daysAgo(12), daysAgo(20));
        assertEquals(3, StreakCalculator.longest(dates));
    }

    // ---------------- model: tren ----------------

    private static MoodTrend trend(int analyzed, double average, int previous, double previousAverage) {
        return new MoodTrend(7, TODAY.minusDays(6), TODAY, List.of(), analyzed, average, previous, previousAverage,
                null, null);
    }

    @Test
    void trendWithoutEntriesIsEmptyAndHasNoComparison() {
        MoodTrend t = trend(0, 0.0, 3, 4.0);
        assertTrue(t.isEmpty());
        assertFalse(t.hasComparison());
        assertEquals(0.0, t.change(), 0.0001);
        assertEquals(Direction.STABLE, t.direction());
    }

    @Test
    void trendNeedsBothPeriodsToCompare() {
        assertFalse(trend(3, 4.0, 0, 0.0).hasComparison());
        assertEquals(0.0, trend(3, 4.0, 0, 0.0).change(), 0.0001);
        assertTrue(trend(3, 4.0, 2, 3.0).hasComparison());
        assertFalse(trend(3, 4.0, 2, 3.0).isEmpty());
    }

    @Test
    void trendDirectionUsesAStableBand() {
        assertEquals(1.0, trend(3, 4.0, 2, 3.0).change(), 0.0001);
        assertEquals(Direction.UP, trend(3, 4.0, 2, 3.0).direction());
        assertEquals(Direction.DOWN, trend(3, 2.0, 2, 3.0).direction());
        assertEquals(Direction.STABLE, trend(3, 3.1, 2, 3.0).direction());
        assertEquals(Direction.STABLE, trend(3, 2.9, 2, 3.0).direction());
        assertEquals(0.2, MoodTrend.STABLE_BAND, 0.0001);
    }

    @Test
    void trendRecordsExposeEveryComponent() {
        TrendPoint best = new TrendPoint(TODAY, 4.5, 2, Mood.CALM);
        TrendPoint worst = new TrendPoint(TODAY.minusDays(1), 1.0, 1, Mood.SAD);
        MoodTrend t = new MoodTrend(7, TODAY.minusDays(6), TODAY, List.of(worst, best), 3, 3.0, 4, 2.5, best, worst);

        assertEquals(TODAY, best.date());
        assertEquals(4.5, best.averageScore(), 0.0001);
        assertEquals(2, best.entryCount());
        assertEquals(Mood.CALM, best.lastMood());

        assertEquals(7, t.days());
        assertEquals(TODAY.minusDays(6), t.from());
        assertEquals(TODAY, t.to());
        assertEquals(2, t.points().size());
        assertEquals(3, t.analyzedEntries());
        assertEquals(3.0, t.averageScore(), 0.0001);
        assertEquals(4, t.previousEntries());
        assertEquals(2.5, t.previousAverage(), 0.0001);
        assertSame(best, t.best());
        assertSame(worst, t.worst());
    }

    // ---------------- model: streak ----------------

    private static StreakStats stats(int current, StreakBadge next, Reminder reminder) {
        return new StreakStats(current, 10, true, TODAY, next, next == null ? 0 : next.days() - current,
                List.of(new BadgeStatus(StreakBadge.SPARK, true)), reminder);
    }

    @Test
    void streakProgressIsPercentTowardTheNextBadge() {
        assertEquals(42, stats(3, StreakBadge.WEEK, Reminder.NONE).progressPercent());
        assertEquals(0, stats(0, StreakBadge.SPARK, Reminder.NONE).progressPercent());
        assertEquals(100, stats(400, null, Reminder.NONE).progressPercent());
    }

    @Test
    void streakRecordsExposeEveryComponent() {
        StreakStats s = stats(3, StreakBadge.WEEK, Reminder.KEEP_STREAK);
        assertEquals(3, s.current());
        assertEquals(10, s.longest());
        assertTrue(s.writtenToday());
        assertEquals(TODAY, s.lastEntryDate());
        assertEquals(StreakBadge.WEEK, s.nextBadge());
        assertEquals(4, s.daysToNextBadge());
        assertEquals(1, s.badges().size());
        assertEquals(Reminder.KEEP_STREAK, s.reminder());
        assertEquals(StreakBadge.SPARK, s.badges().get(0).badge());
        assertTrue(s.badges().get(0).earned());
        assertEquals(4, Reminder.values().length);
    }

    // ---------------- model: Year in Pixels ----------------

    @Test
    void yearPixelsNavigationAndLookup() {
        LocalDate jan1 = LocalDate.of(2026, 1, 1);
        PixelDay first = new PixelDay(jan1, Mood.HAPPY, 2, false);
        PixelDay second = new PixelDay(jan1.plusDays(1), null, 0, true);
        YearPixels y = new YearPixels(2026, 2025, 2027, List.of(first, second), Map.of(Mood.HAPPY, 1L), 1, 1, 1);

        assertEquals(2026, y.year());
        assertEquals(2025, y.earliestYear());
        assertEquals(2027, y.latestYear());
        assertEquals(2, y.days().size());
        assertEquals(1L, y.moodCounts().get(Mood.HAPPY));
        assertEquals(1, y.writtenDays());
        assertEquals(1, y.analyzedDays());
        assertEquals(1, y.longestStreak());
        assertTrue(y.hasPrevious());
        assertTrue(y.hasNext());
        assertSame(first, y.on(jan1));
        assertSame(second, y.on(LocalDate.of(2026, 1, 2)));

        assertEquals(jan1, first.date());
        assertEquals(Mood.HAPPY, first.mood());
        assertEquals(2, first.entryCount());
        assertFalse(first.future());
        assertNull(second.mood());
        assertTrue(second.future());
    }

    @Test
    void yearPixelsAtTheEdgesHaveNoNeighbour() {
        YearPixels y = new YearPixels(2026, 2026, 2026, List.of(), Map.of(), 0, 0, 0);
        assertFalse(y.hasPrevious());
        assertFalse(y.hasNext());
    }
}

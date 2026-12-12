package org.delcom.ifs25016springbootjournal.usecase;

import org.delcom.ifs25016springbootjournal.TestSupport;
import org.delcom.ifs25016springbootjournal.TestSupport.FakeAi;
import org.delcom.ifs25016springbootjournal.adapter.repository.inmemory.InMemoryJournalEntryRepository;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.Direction;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.MoodTrend;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.PixelDay;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.TrendPoint;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.YearPixels;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MoodHistoryUseCaseTest {

    private static final String TEXT = "Catatan harian yang cukup panjang untuk lolos validasi.";
    private static final int ALICE = 1;
    private static final int BOB = 2;
    private static final LocalDate TODAY = TestSupport.TODAY;

    private FakeAi ai;
    private JournalUseCase journals;
    private MoodHistoryUseCase history;

    @BeforeEach
    void setUp() {
        InMemoryJournalEntryRepository entries = new InMemoryJournalEntryRepository();
        ai = new FakeAi();
        journals = new JournalUseCase(entries, ai, TestSupport.clock());
        history = new MoodHistoryUseCase(entries, TestSupport.clock());
    }

    private void write(int userId, LocalDate day, Mood mood) {
        ai.nextMood = mood;
        int id = journals.create(userId, "Judul", TEXT, day).getId();
        journals.analyze(userId, id, false);
    }

    private void writeUnanalyzed(int userId, LocalDate day) {
        journals.create(userId, "Judul", TEXT, day);
    }

    private static LocalDate daysAgo(int n) {
        return TODAY.minusDays(n);
    }

    // ---------------- tren ----------------

    @Test
    void trendWithoutEntriesIsEmpty() {
        MoodTrend t = history.trend(ALICE, 7);
        assertTrue(t.isEmpty());
        assertEquals(7, t.days());
        assertEquals(TODAY, t.to());
        assertEquals(daysAgo(6), t.from());
        assertTrue(t.points().isEmpty());
        assertEquals(0, t.analyzedEntries());
        assertEquals(0.0, t.averageScore(), 0.0001);
        assertEquals(0, t.previousEntries());
        assertEquals(0.0, t.previousAverage(), 0.0001);
        assertNull(t.best());
        assertNull(t.worst());
        assertFalse(t.hasComparison());
    }

    @Test
    void trendAveragesTheScoresOfEachDay() {
        write(ALICE, TODAY, Mood.HAPPY);
        write(ALICE, TODAY, Mood.SAD);
        write(ALICE, daysAgo(1), Mood.CALM);

        MoodTrend t = history.trend(ALICE, 7);

        assertEquals(3, t.analyzedEntries());
        assertEquals((5 + 1 + 4) / 3.0, t.averageScore(), 0.0001);
        assertEquals(2, t.points().size());

        TrendPoint yesterday = t.points().get(0);
        assertEquals(daysAgo(1), yesterday.date());
        assertEquals(4.0, yesterday.averageScore(), 0.0001);
        assertEquals(1, yesterday.entryCount());
        assertEquals(Mood.CALM, yesterday.lastMood());

        TrendPoint today = t.points().get(1);
        assertEquals(TODAY, today.date());
        assertEquals(3.0, today.averageScore(), 0.0001);
        assertEquals(2, today.entryCount());
        assertEquals(Mood.SAD, today.lastMood(), "titik diwarnai mood jurnal terakhir hari itu");

        assertEquals(yesterday, t.best());
        assertEquals(today, t.worst());
    }

    @Test
    void trendPointsAreSortedByDateEvenWhenEntriesAreWrittenOutOfOrder() {
        write(ALICE, daysAgo(0), Mood.HAPPY);
        write(ALICE, daysAgo(5), Mood.SAD);
        write(ALICE, daysAgo(2), Mood.NEUTRAL);

        MoodTrend t = history.trend(ALICE, 7);

        assertEquals(daysAgo(5), t.points().get(0).date());
        assertEquals(daysAgo(2), t.points().get(1).date());
        assertEquals(daysAgo(0), t.points().get(2).date());
    }

    @Test
    void bestDayPrefersTheMostRecentOnATie() {
        write(ALICE, daysAgo(4), Mood.HAPPY);
        write(ALICE, daysAgo(2), Mood.HAPPY);
        write(ALICE, daysAgo(1), Mood.CALM);

        MoodTrend t = history.trend(ALICE, 7);

        assertEquals(daysAgo(2), t.best().date());
        assertEquals(daysAgo(1), t.worst().date());
    }

    @Test
    void worstDayPrefersTheMostRecentOnATie() {
        write(ALICE, daysAgo(4), Mood.SAD);
        write(ALICE, daysAgo(3), Mood.HAPPY);
        write(ALICE, daysAgo(1), Mood.ANGRY);

        MoodTrend t = history.trend(ALICE, 7);

        assertEquals(daysAgo(1), t.worst().date());
        assertEquals(daysAgo(3), t.best().date());
    }

    @Test
    void trendIgnoresUnanalyzedEntriesAndOtherUsers() {
        writeUnanalyzed(ALICE, TODAY);
        write(ALICE, daysAgo(1), Mood.CALM);
        write(BOB, TODAY, Mood.ANGRY);

        MoodTrend t = history.trend(ALICE, 7);

        assertEquals(1, t.analyzedEntries());
        assertEquals(1, t.points().size());
        assertEquals(4.0, t.averageScore(), 0.0001);
    }

    @Test
    void trendWindowsAreInclusiveAtBothEnds() {
        write(ALICE, daysAgo(6), Mood.HAPPY);   // hari pertama periode ini
        write(ALICE, daysAgo(7), Mood.SAD);     // hari terakhir periode sebelumnya
        write(ALICE, daysAgo(13), Mood.NEUTRAL); // hari pertama periode sebelumnya
        write(ALICE, daysAgo(14), Mood.ANGRY);  // di luar kedua periode

        MoodTrend t = history.trend(ALICE, 7);

        assertEquals(1, t.analyzedEntries());
        assertEquals(5.0, t.averageScore(), 0.0001);
        assertEquals(2, t.previousEntries());
        assertEquals(2.0, t.previousAverage(), 0.0001);
    }

    @Test
    void trendImprovesComparedWithThePreviousPeriod() {
        write(ALICE, TODAY, Mood.HAPPY);
        write(ALICE, daysAgo(10), Mood.NEUTRAL);

        MoodTrend t = history.trend(ALICE, 7);

        assertTrue(t.hasComparison());
        assertEquals(2.0, t.change(), 0.0001);
        assertEquals(Direction.UP, t.direction());
    }

    @Test
    void trendDeclinesComparedWithThePreviousPeriod() {
        write(ALICE, TODAY, Mood.SAD);
        write(ALICE, daysAgo(10), Mood.CALM);

        assertEquals(Direction.DOWN, history.trend(ALICE, 7).direction());
    }

    @Test
    void trendIsStableWhenTheAverageBarelyMoves() {
        write(ALICE, TODAY, Mood.CALM);
        write(ALICE, daysAgo(10), Mood.CALM);

        MoodTrend t = history.trend(ALICE, 7);

        assertTrue(t.hasComparison());
        assertEquals(Direction.STABLE, t.direction());
    }

    @Test
    void trendWithoutAPreviousPeriodHasNothingToCompare() {
        write(ALICE, TODAY, Mood.HAPPY);

        MoodTrend t = history.trend(ALICE, 7);

        assertFalse(t.hasComparison());
        assertEquals(Direction.STABLE, t.direction());
    }

    @Test
    void trendRangeIsClampedToAValidSpan() {
        assertEquals(1, history.trend(ALICE, 0).days());
        assertEquals(1, history.trend(ALICE, -5).days());
        assertEquals(30, history.trend(ALICE, 30).days());
        assertEquals(MoodHistoryUseCase.MAX_TREND_DAYS, history.trend(ALICE, 1000).days());
        assertEquals(TODAY, history.trend(ALICE, 1).from());
    }

    @Test
    void offeredTrendRangesAreWeekMonthAndQuarter() {
        assertEquals(java.util.List.of(7, 30, 90), MoodHistoryUseCase.TREND_RANGES);
    }

    // ---------------- Year in Pixels ----------------

    @Test
    void yearInPixelsWithoutEntriesCoversTheCurrentYear() {
        YearPixels y = history.yearInPixels(ALICE, 2026);

        assertEquals(2026, y.year());
        assertEquals(2026, y.earliestYear());
        assertEquals(2026, y.latestYear());
        assertEquals(365, y.days().size());
        assertTrue(y.moodCounts().isEmpty());
        assertEquals(0, y.writtenDays());
        assertEquals(0, y.analyzedDays());
        assertEquals(0, y.longestStreak());
        assertFalse(y.hasPrevious());
        assertFalse(y.hasNext());
        assertEquals(LocalDate.of(2026, 1, 1), y.days().get(0).date());
        assertEquals(LocalDate.of(2026, 12, 31), y.days().get(364).date());
    }

    @Test
    void yearInPixelsSummarisesTheYear() {
        write(ALICE, LocalDate.of(2025, 6, 1), Mood.HAPPY);
        write(ALICE, LocalDate.of(2026, 12, 1), Mood.CALM);
        write(ALICE, LocalDate.of(2026, 12, 2), Mood.CALM);
        write(ALICE, LocalDate.of(2026, 12, 3), Mood.SAD);
        writeUnanalyzed(ALICE, LocalDate.of(2026, 12, 6));
        write(ALICE, LocalDate.of(2026, 12, 8), Mood.HAPPY);
        write(ALICE, LocalDate.of(2026, 12, 8), Mood.NEUTRAL);
        write(BOB, LocalDate.of(2026, 12, 4), Mood.ANGRY);

        YearPixels y = history.yearInPixels(ALICE, 2026);

        assertEquals(2026, y.year());
        assertEquals(2025, y.earliestYear());
        assertEquals(2026, y.latestYear());
        assertEquals(365, y.days().size());
        assertEquals(5, y.writtenDays());
        assertEquals(4, y.analyzedDays());
        assertEquals(3, y.longestStreak());
        assertEquals(2L, y.moodCounts().get(Mood.CALM));
        assertEquals(1L, y.moodCounts().get(Mood.SAD));
        assertEquals(1L, y.moodCounts().get(Mood.NEUTRAL));
        assertNull(y.moodCounts().get(Mood.HAPPY), "jurnal 2025 dan mood yang tertimpa tidak ikut dihitung");
        assertTrue(y.hasPrevious());
        assertFalse(y.hasNext());

        PixelDay calm = y.on(LocalDate.of(2026, 12, 1));
        assertEquals(Mood.CALM, calm.mood());
        assertEquals(1, calm.entryCount());
        assertFalse(calm.future());

        PixelDay unanalyzed = y.on(LocalDate.of(2026, 12, 6));
        assertNull(unanalyzed.mood());
        assertEquals(1, unanalyzed.entryCount());

        PixelDay twoEntries = y.on(LocalDate.of(2026, 12, 8));
        assertEquals(Mood.NEUTRAL, twoEntries.mood(), "mood jurnal terakhir hari itu yang dipakai");
        assertEquals(2, twoEntries.entryCount());
        assertFalse(twoEntries.future());

        PixelDay empty = y.on(LocalDate.of(2026, 12, 4));
        assertNull(empty.mood());
        assertEquals(0, empty.entryCount());
        assertFalse(empty.future());

        assertTrue(y.on(LocalDate.of(2026, 12, 9)).future());
        assertTrue(y.on(LocalDate.of(2026, 12, 31)).future());
        assertFalse(y.on(LocalDate.of(2026, 1, 1)).future());
    }

    @Test
    void yearInPixelsCanShowAnEarlierYear() {
        write(ALICE, LocalDate.of(2025, 6, 1), Mood.HAPPY);
        write(ALICE, LocalDate.of(2026, 12, 1), Mood.CALM);

        YearPixels y = history.yearInPixels(ALICE, 2025);

        assertEquals(2025, y.year());
        assertFalse(y.hasPrevious());
        assertTrue(y.hasNext());
        assertEquals(1, y.writtenDays());
        assertEquals(1L, y.moodCounts().get(Mood.HAPPY));
        assertEquals(Mood.HAPPY, y.on(LocalDate.of(2025, 6, 1)).mood());
        assertTrue(y.days().stream().noneMatch(PixelDay::future));
    }

    @Test
    void yearInPixelsClampsTheRequestedYear() {
        write(ALICE, LocalDate.of(2025, 6, 1), Mood.HAPPY);

        assertEquals(2025, history.yearInPixels(ALICE, 1990).year());
        assertEquals(2026, history.yearInPixels(ALICE, 2100).year());
    }

    @Test
    void yearInPixelsHandlesLeapYears() {
        write(ALICE, LocalDate.of(2024, 2, 29), Mood.CALM);

        YearPixels y = history.yearInPixels(ALICE, 2024);

        assertEquals(366, y.days().size());
        assertEquals(Mood.CALM, y.on(LocalDate.of(2024, 2, 29)).mood());
        assertEquals(LocalDate.of(2024, 12, 31), y.days().get(365).date());
    }
}

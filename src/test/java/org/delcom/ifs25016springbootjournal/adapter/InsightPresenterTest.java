package org.delcom.ifs25016springbootjournal.adapter;

import org.delcom.ifs25016springbootjournal.adapter.presenter.DateFormatter;
import org.delcom.ifs25016springbootjournal.adapter.presenter.InsightPresenter;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.entity.StreakBadge;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.Direction;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.MoodTrend;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.PixelDay;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.Reminder;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.StreakStats;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.TrendPoint;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InsightPresenterTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 8);

    private static MoodTrend trend(int analyzed, double average, int previous, double previousAverage) {
        return new MoodTrend(30, TODAY.minusDays(29), TODAY, List.of(), analyzed, average, previous,
                previousAverage, null, null);
    }

    private static StreakStats stats(int current, StreakBadge next, Reminder reminder) {
        return new StreakStats(current, current, false, null, next, next == null ? 0 : next.days() - current,
                List.of(), reminder);
    }

    @Test
    void scoreUsesOneDecimalAndACommaSeparator() {
        assertEquals("3,5", InsightPresenter.score(3.5));
        assertEquals("4,0", InsightPresenter.score(4.0));
        assertEquals("2,3", InsightPresenter.score(2.333));
    }

    @Test
    void directionLabelsCoverEveryDirection() {
        assertEquals("▲ Membaik", InsightPresenter.directionLabel(Direction.UP));
        assertEquals("▼ Menurun", InsightPresenter.directionLabel(Direction.DOWN));
        assertEquals("▬ Stabil", InsightPresenter.directionLabel(Direction.STABLE));
    }

    @Test
    void changeTextExplainsTheComparison() {
        assertEquals("Belum ada periode pembanding", InsightPresenter.changeText(trend(0, 0.0, 3, 4.0)));
        assertEquals("Belum ada periode pembanding", InsightPresenter.changeText(trend(3, 4.0, 0, 0.0)));
        assertEquals("+0,6 dibanding 30 hari sebelumnya", InsightPresenter.changeText(trend(3, 4.0, 3, 3.4)));
        assertEquals("−1,5 dibanding 30 hari sebelumnya", InsightPresenter.changeText(trend(3, 2.0, 3, 3.5)));
    }

    @Test
    void changeTextNeverShowsASignForAnInvisibleDifference() {
        assertEquals("±0,0 dibanding 30 hari sebelumnya", InsightPresenter.changeText(trend(3, 3.04, 3, 3.0)));
        assertEquals("±0,0 dibanding 30 hari sebelumnya", InsightPresenter.changeText(trend(3, 2.96, 3, 3.0)));
    }

    @Test
    void dayScoreShowsDateAndScoreOrADashWhenMissing() {
        assertEquals("–", InsightPresenter.dayScore(null));
        TrendPoint point = new TrendPoint(TODAY, 4.5, 2, Mood.CALM);
        assertEquals(DateFormatter.dayMonth(TODAY) + " · 4,5", InsightPresenter.dayScore(point));
    }

    @Test
    void reminderTextExistsOnlyWhenThereIsSomethingToSay() {
        assertNull(InsightPresenter.reminderText(stats(5, StreakBadge.WEEK, Reminder.NONE)));

        String keep = InsightPresenter.reminderText(stats(5, StreakBadge.WEEK, Reminder.KEEP_STREAK));
        assertTrue(keep.contains("Streak 5 hari"), keep);

        String restart = InsightPresenter.reminderText(stats(0, StreakBadge.SPARK, Reminder.RESTART));
        assertTrue(restart.contains("terputus"), restart);

        String welcome = InsightPresenter.reminderText(stats(0, StreakBadge.SPARK, Reminder.WELCOME));
        assertTrue(welcome.contains("jurnal pertamamu"), welcome);
    }

    @Test
    void nextBadgeTextShowsRemainingDaysOrCongratulates() {
        assertEquals("Berikutnya: Seminggu Penuh · 4 hari lagi",
                InsightPresenter.nextBadgeText(stats(3, StreakBadge.WEEK, Reminder.NONE)));
        assertTrue(InsightPresenter.nextBadgeText(stats(400, null, Reminder.NONE)).contains("Semua lencana"));
    }

    @Test
    void pixelTooltipDescribesEachKindOfDay() {
        String date = DateFormatter.dayMonthYear(TODAY);
        assertEquals(date, InsightPresenter.pixelTooltip(new PixelDay(TODAY, null, 0, true)));
        assertEquals(date + " · Bahagia · 2 jurnal",
                InsightPresenter.pixelTooltip(new PixelDay(TODAY, Mood.HAPPY, 2, false)));
        assertEquals(date + " · 1 jurnal, belum dianalisis",
                InsightPresenter.pixelTooltip(new PixelDay(TODAY, null, 1, false)));
        assertEquals(date + " · Belum ada jurnal",
                InsightPresenter.pixelTooltip(new PixelDay(TODAY, null, 0, false)));
    }
}

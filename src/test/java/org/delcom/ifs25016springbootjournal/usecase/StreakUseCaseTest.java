package org.delcom.ifs25016springbootjournal.usecase;

import org.delcom.ifs25016springbootjournal.TestSupport;
import org.delcom.ifs25016springbootjournal.TestSupport.FakeAi;
import org.delcom.ifs25016springbootjournal.adapter.repository.inmemory.InMemoryJournalEntryRepository;
import org.delcom.ifs25016springbootjournal.domain.entity.StreakBadge;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.BadgeStatus;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.Reminder;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.StreakStats;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StreakUseCaseTest {

    private static final String TEXT = "Catatan harian yang cukup panjang untuk lolos validasi.";
    private static final int ALICE = 1;
    private static final int BOB = 2;
    private static final LocalDate TODAY = TestSupport.TODAY;

    private JournalUseCase journals;
    private StreakUseCase streak;

    @BeforeEach
    void setUp() {
        InMemoryJournalEntryRepository entries = new InMemoryJournalEntryRepository();
        journals = new JournalUseCase(entries, new FakeAi(), TestSupport.clock());
        streak = new StreakUseCase(entries, TestSupport.clock());
    }

    private void write(int userId, int daysAgo) {
        journals.create(userId, "Judul", TEXT, TODAY.minusDays(daysAgo));
    }

    private static long earned(StreakStats s) {
        return s.badges().stream().filter(BadgeStatus::earned).count();
    }

    @Test
    void newUserGetsAWelcomeReminder() {
        StreakStats s = streak.load(ALICE);

        assertEquals(0, s.current());
        assertEquals(0, s.longest());
        assertFalse(s.writtenToday());
        assertNull(s.lastEntryDate());
        assertEquals(StreakBadge.SPARK, s.nextBadge());
        assertEquals(3, s.daysToNextBadge());
        assertEquals(StreakBadge.values().length, s.badges().size());
        assertEquals(0, earned(s));
        assertEquals(0, s.progressPercent());
        assertEquals(Reminder.WELCOME, s.reminder());
    }

    @Test
    void writingTodayCountsTheStreakAndSilencesTheReminder() {
        write(ALICE, 0);
        write(ALICE, 1);
        write(ALICE, 2);

        StreakStats s = streak.load(ALICE);

        assertEquals(3, s.current());
        assertEquals(3, s.longest());
        assertTrue(s.writtenToday());
        assertEquals(TODAY, s.lastEntryDate());
        assertEquals(StreakBadge.WEEK, s.nextBadge());
        assertEquals(4, s.daysToNextBadge());
        assertEquals(42, s.progressPercent());
        assertEquals(Reminder.NONE, s.reminder());

        assertEquals(1, earned(s));
        BadgeStatus first = s.badges().get(0);
        assertEquals(StreakBadge.SPARK, first.badge());
        assertTrue(first.earned());
        assertFalse(s.badges().get(1).earned());
    }

    @Test
    void aStreakOfYesterdayCanStillBeSavedToday() {
        write(ALICE, 1);
        write(ALICE, 2);

        StreakStats s = streak.load(ALICE);

        assertEquals(2, s.current());
        assertFalse(s.writtenToday());
        assertEquals(TODAY.minusDays(1), s.lastEntryDate());
        assertEquals(Reminder.KEEP_STREAK, s.reminder());
    }

    @Test
    void aBrokenStreakKeepsItsBadgesAndAsksToRestart() {
        for (int i = 3; i <= 9; i++) {
            write(ALICE, i);
        }

        StreakStats s = streak.load(ALICE);

        assertEquals(0, s.current());
        assertEquals(7, s.longest());
        assertEquals(TODAY.minusDays(3), s.lastEntryDate());
        assertEquals(StreakBadge.SPARK, s.nextBadge());
        assertEquals(2, earned(s), "lencana dihitung dari streak terpanjang, bukan yang sedang berjalan");
        assertEquals(Reminder.RESTART, s.reminder());
    }

    @Test
    void streaksLongerThanAYearAreNotCapped() {
        for (int i = 0; i <= 365; i++) {
            write(ALICE, i);
        }

        StreakStats s = streak.load(ALICE);

        assertEquals(366, s.current());
        assertEquals(366, s.longest());
        assertNull(s.nextBadge());
        assertEquals(0, s.daysToNextBadge());
        assertEquals(100, s.progressPercent());
        assertEquals(StreakBadge.values().length, earned(s));
        assertEquals(Reminder.NONE, s.reminder());
    }

    @Test
    void otherUsersEntriesDoNotCount() {
        write(BOB, 0);
        write(BOB, 1);

        StreakStats s = streak.load(ALICE);

        assertEquals(0, s.current());
        assertEquals(Reminder.WELCOME, s.reminder());
    }

    @Test
    void severalEntriesOnTheSameDayCountOnce() {
        write(ALICE, 0);
        write(ALICE, 0);
        write(ALICE, 1);

        assertEquals(2, streak.load(ALICE).current());
    }
}

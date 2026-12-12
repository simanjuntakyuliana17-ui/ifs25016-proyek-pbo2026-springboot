package org.delcom.ifs25016springbootjournal.usecase;

import org.delcom.ifs25016springbootjournal.TestSupport;
import org.delcom.ifs25016springbootjournal.TestSupport.FakeAi;
import org.delcom.ifs25016springbootjournal.adapter.repository.inmemory.InMemoryJournalEntryRepository;
import org.delcom.ifs25016springbootjournal.adapter.repository.inmemory.InMemoryMoodSummaryRepository;
import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.entity.MoodSummary;
import org.delcom.ifs25016springbootjournal.domain.exception.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeeklySummaryUseCaseTest {

    private static final int ALICE = 1;
    private static final String TEXT = "Catatan harian yang cukup panjang untuk lolos validasi.";

    private InMemoryJournalEntryRepository entries;
    private InMemoryMoodSummaryRepository summaries;
    private FakeAi ai;
    private JournalUseCase journals;
    private WeeklySummaryUseCase weekly;

    @BeforeEach
    void setUp() {
        entries = new InMemoryJournalEntryRepository();
        summaries = new InMemoryMoodSummaryRepository();
        ai = new FakeAi();
        journals = new JournalUseCase(entries, ai, TestSupport.clock());
        weekly = new WeeklySummaryUseCase(entries, summaries, journals, ai, TestSupport.clock());
    }

    private JournalEntry write(String title, LocalDate day, Mood mood) {
        ai.nextMood = mood;
        JournalEntry e = journals.create(ALICE, title, TEXT, day);
        return journals.analyze(ALICE, e.getId(), false);
    }

    @Test
    void weekStartIsAlwaysMonday() {
        assertEquals(TestSupport.MONDAY, WeeklySummaryUseCase.weekStart(TestSupport.TODAY));
        assertEquals(TestSupport.MONDAY, WeeklySummaryUseCase.weekStart(TestSupport.MONDAY));
        assertEquals(TestSupport.MONDAY, WeeklySummaryUseCase.weekStart(LocalDate.of(2026, 12, 13)));
        assertEquals(LocalDate.of(2026, 12, 14), WeeklySummaryUseCase.weekStart(LocalDate.of(2026, 12, 14)));
        assertEquals(TestSupport.MONDAY, weekly.currentWeekStart());
    }

    @Test
    void generateWithoutEntriesIsRejected() {
        assertThrows(ValidationException.class, () -> weekly.generate(ALICE, TestSupport.TODAY, false));
        assertEquals(0, ai.weeklyCalls);
    }

    @Test
    void generateBuildsAndStoresSummaryWithDominantMood() {
        write("Senin", TestSupport.MONDAY, Mood.SAD);
        write("Selasa", TestSupport.TODAY, Mood.HAPPY);
        write("Selasa 2", TestSupport.TODAY, Mood.HAPPY);

        MoodSummary s = weekly.generate(ALICE, TestSupport.TODAY, false);
        assertEquals(TestSupport.MONDAY, s.getWeekStart());
        assertEquals(TestSupport.MONDAY.plusDays(6), s.getWeekEnd());
        assertEquals(3, s.getEntryCount());
        assertEquals(Mood.HAPPY, s.getDominantMood());
        assertEquals(2L, s.countsMap().get(Mood.HAPPY));
        assertEquals(1L, s.countsMap().get(Mood.SAD));
        assertEquals("ringkasan 3", s.getSummary());
        assertEquals("saran", s.getAdvice());
        assertEquals(1, s.highlightList().size());
        assertEquals(1, summaries.count());
        assertTrue(weekly.find(ALICE, TestSupport.MONDAY.plusDays(3)).isPresent());
    }

    @Test
    void tieBreaksTowardTheMostRecentMood() {
        write("Senin", TestSupport.MONDAY, Mood.SAD);
        write("Selasa", TestSupport.TODAY, Mood.CALM);
        assertEquals(Mood.CALM, weekly.generate(ALICE, TestSupport.TODAY, false).getDominantMood());
    }

    @Test
    void unchangedWeekReusesStoredSummaryWithoutCallingAi() {
        write("Senin", TestSupport.MONDAY, Mood.CALM);
        MoodSummary first = weekly.generate(ALICE, TestSupport.TODAY, false);
        assertEquals(1, ai.weeklyCalls);

        MoodSummary second = weekly.generate(ALICE, TestSupport.TODAY, false);
        assertEquals(1, ai.weeklyCalls);
        assertEquals(first.getId(), second.getId());
        assertEquals(1, summaries.count());
    }

    @Test
    void newOrEditedEntryInvalidatesCacheAndUpdatesSameRow() {
        write("Senin", TestSupport.MONDAY, Mood.CALM);
        MoodSummary first = weekly.generate(ALICE, TestSupport.TODAY, false);

        write("Selasa", TestSupport.TODAY, Mood.HAPPY);
        MoodSummary second = weekly.generate(ALICE, TestSupport.TODAY, false);
        assertEquals(2, ai.weeklyCalls);
        assertEquals(first.getId(), second.getId());
        assertEquals(2, second.getEntryCount());
        assertEquals(1, summaries.count());
    }

    @Test
    void forceRegeneratesEvenWhenUnchanged() {
        write("Senin", TestSupport.MONDAY, Mood.CALM);
        weekly.generate(ALICE, TestSupport.TODAY, false);
        weekly.generate(ALICE, TestSupport.TODAY, true);
        assertEquals(2, ai.weeklyCalls);
    }

    @Test
    void unanalyzedEntriesAreAnalyzedAutomatically() {
        journals.create(ALICE, "Belum", TEXT, TestSupport.TODAY);
        ai.nextMood = Mood.ANXIOUS;
        MoodSummary s = weekly.generate(ALICE, TestSupport.TODAY, false);
        assertEquals(Mood.ANXIOUS, s.getDominantMood());
        assertEquals(1, ai.moodCalls);
    }

    @Test
    void summariesAreSeparatePerUserAndPerWeek() {
        write("Alice", TestSupport.TODAY, Mood.CALM);
        weekly.generate(ALICE, TestSupport.TODAY, false);
        assertTrue(weekly.find(2, TestSupport.TODAY).isEmpty());
        assertTrue(weekly.find(ALICE, TestSupport.TODAY.minusDays(7)).isEmpty());
        assertThrows(ValidationException.class, () -> weekly.generate(2, TestSupport.TODAY, false));
        assertSame(TestSupport.MONDAY, TestSupport.MONDAY);
    }
}

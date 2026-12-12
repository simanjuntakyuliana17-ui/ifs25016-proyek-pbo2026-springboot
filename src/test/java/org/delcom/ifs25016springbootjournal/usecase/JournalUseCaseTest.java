package org.delcom.ifs25016springbootjournal.usecase;

import org.delcom.ifs25016springbootjournal.TestSupport;
import org.delcom.ifs25016springbootjournal.TestSupport.FakeAi;
import org.delcom.ifs25016springbootjournal.adapter.repository.inmemory.InMemoryJournalEntryRepository;
import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.exception.AiServiceException;
import org.delcom.ifs25016springbootjournal.domain.exception.EntityNotFoundException;
import org.delcom.ifs25016springbootjournal.domain.exception.ValidationException;
import org.delcom.ifs25016springbootjournal.domain.model.JournalQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JournalUseCaseTest {

    private static final int ALICE = 1;
    private static final int BOB = 2;
    private static final String LONG_TEXT = "Hari ini aku merasa cukup baik dan banyak bersyukur.";

    private InMemoryJournalEntryRepository repo;
    private FakeAi ai;
    private JournalUseCase journals;

    @BeforeEach
    void setUp() {
        repo = new InMemoryJournalEntryRepository();
        ai = new FakeAi();
        journals = new JournalUseCase(repo, ai, TestSupport.clock());
    }

    @Test
    void createTrimsAndStoresEntry() {
        JournalEntry e = journals.create(ALICE, "  Judul  ", "  " + LONG_TEXT + "  ", TestSupport.TODAY);
        assertNotNull(e.getId());
        assertEquals("Judul", e.getTitle());
        assertEquals(LONG_TEXT, e.getContent());
        assertEquals(ALICE, e.getUserId());
        assertFalse(e.isAnalyzed());
        assertNotNull(e.getCreatedAt());
    }

    @Test
    void createValidatesTitleContentAndDate() {
        assertThrows(ValidationException.class, () -> journals.create(ALICE, " ", LONG_TEXT, TestSupport.TODAY));
        assertThrows(ValidationException.class, () -> journals.create(ALICE, null, LONG_TEXT, TestSupport.TODAY));
        assertThrows(ValidationException.class,
                () -> journals.create(ALICE, "x".repeat(JournalUseCase.MAX_TITLE + 1), LONG_TEXT, TestSupport.TODAY));
        assertThrows(ValidationException.class, () -> journals.create(ALICE, "Judul", "pendek", TestSupport.TODAY));
        assertThrows(ValidationException.class, () -> journals.create(ALICE, "Judul", null, TestSupport.TODAY));
        assertThrows(ValidationException.class,
                () -> journals.create(ALICE, "Judul", "x".repeat(JournalUseCase.MAX_CONTENT + 1), TestSupport.TODAY));
        assertThrows(ValidationException.class, () -> journals.create(ALICE, "Judul", LONG_TEXT, null));
        assertThrows(ValidationException.class,
                () -> journals.create(ALICE, "Judul", LONG_TEXT, TestSupport.TODAY.plusDays(1)));
        assertEquals(0, repo.count());
    }

    @Test
    void userCannotReadUpdateDeleteOrAnalyzeAnotherUsersEntry() {
        JournalEntry e = journals.create(ALICE, "Rahasia", LONG_TEXT, TestSupport.TODAY);
        int id = e.getId();
        assertThrows(EntityNotFoundException.class, () -> journals.get(BOB, id));
        assertThrows(EntityNotFoundException.class, () -> journals.update(BOB, id, "Ubah", LONG_TEXT, TestSupport.TODAY));
        assertThrows(EntityNotFoundException.class, () -> journals.delete(BOB, id));
        assertThrows(EntityNotFoundException.class, () -> journals.analyze(BOB, id, false));
        assertThrows(EntityNotFoundException.class, () -> journals.reflect(BOB, id, false));
        assertEquals(0, ai.moodCalls);
        assertEquals("Rahasia", journals.get(ALICE, id).getTitle());
    }

    @Test
    void listAndCountOnlyReturnTheCallersEntries() {
        journals.create(ALICE, "A1", LONG_TEXT, TestSupport.TODAY);
        journals.create(ALICE, "A2", LONG_TEXT, TestSupport.TODAY.minusDays(1));
        journals.create(BOB, "B1", LONG_TEXT, TestSupport.TODAY);
        assertEquals(2, journals.list(JournalQuery.forUser(ALICE)).size());
        assertEquals(1, journals.list(JournalQuery.forUser(BOB)).size());
        assertEquals(2, journals.count(JournalQuery.forUser(ALICE)));
        // urut terbaru dulu
        assertEquals("A1", journals.list(JournalQuery.forUser(ALICE)).get(0).getTitle());
    }

    @Test
    void getUnknownEntryThrowsNotFound() {
        assertThrows(EntityNotFoundException.class, () -> journals.get(ALICE, 12345));
    }

    @Test
    void analyzeStoresResultAndReusesItWithoutCallingAiAgain() {
        int id = journals.create(ALICE, "Judul", LONG_TEXT, TestSupport.TODAY).getId();
        ai.nextMood = Mood.CALM;

        JournalEntry first = journals.analyze(ALICE, id, false);
        assertEquals(Mood.CALM, first.getMood());
        assertEquals(88, first.getMoodConfidence());
        assertEquals(4, first.getMoodScore());
        assertEquals(List.of("Pemicu AI"), first.aiTriggerList());
        assertEquals("refleksi CALM", first.getReflection());
        assertEquals("penguat", first.getReflectionAffirmation());
        assertEquals(List.of("kata", "kunci"), first.keywordList());
        assertNotNull(first.getAnalyzedAt());
        assertEquals(1, ai.moodCalls);

        // dibuka ulang: hasil dari database, AI tidak dipanggil lagi
        ai.nextMood = Mood.ANGRY;
        JournalEntry second = journals.analyze(ALICE, id, false);
        assertEquals(Mood.CALM, second.getMood());
        assertEquals(1, ai.moodCalls);

        // dipaksa: analisis ulang
        JournalEntry forced = journals.analyze(ALICE, id, true);
        assertEquals(Mood.ANGRY, forced.getMood());
        assertEquals(2, ai.moodCalls);
    }

    @Test
    void analysisIsPersistedInRepository() {
        int id = journals.create(ALICE, "Judul", LONG_TEXT, TestSupport.TODAY).getId();
        journals.analyze(ALICE, id, false);
        assertEquals(Mood.HAPPY, repo.findById(id).orElseThrow().getMood());
    }

    @Test
    void editingTextClearsStaleAnalysisButEditingOnlyDateKeepsIt() {
        int id = journals.create(ALICE, "Judul", LONG_TEXT, TestSupport.TODAY).getId();
        journals.reflect(ALICE, id, false);
        assertTrue(journals.get(ALICE, id).isAnalyzed());

        JournalEntry dateOnly = journals.update(ALICE, id, "Judul", LONG_TEXT, TestSupport.TODAY.minusDays(2));
        assertTrue(dateOnly.isAnalyzed());
        assertTrue(dateOnly.hasReflection());
        assertEquals(TestSupport.TODAY.minusDays(2), dateOnly.getEntryDate());

        JournalEntry edited = journals.update(ALICE, id, "Judul", LONG_TEXT + " Ada tambahan.", TestSupport.TODAY);
        assertFalse(edited.isAnalyzed());
        assertFalse(edited.hasReflection());
        assertNull(edited.getMood());
    }

    @Test
    void reflectAnalyzesFirstThenCachesReflection() {
        int id = journals.create(ALICE, "Judul", LONG_TEXT, TestSupport.TODAY).getId();
        JournalEntry r = journals.reflect(ALICE, id, false);
        assertTrue(r.isAnalyzed());
        assertEquals("refleksi HAPPY", r.getReflection());
        assertEquals(2, r.questionList().size());
        assertEquals("langkah kecil", r.getReflectionStep());
        assertEquals(1, ai.moodCalls);
        assertEquals(0, ai.reflectCalls); // refleksi sudah ikut dalam satu panggilan analisis

        journals.reflect(ALICE, id, false);
        assertEquals(0, ai.reflectCalls);
        journals.reflect(ALICE, id, true);
        assertEquals(1, ai.reflectCalls);
        assertEquals(1, ai.moodCalls);
    }

    @Test
    void reAnalyzingRefreshesReflectionToMatchNewMood() {
        int id = journals.create(ALICE, "Judul", LONG_TEXT, TestSupport.TODAY).getId();
        journals.reflect(ALICE, id, false);
        ai.nextMood = Mood.SAD;
        JournalEntry again = journals.analyze(ALICE, id, true);
        assertEquals("refleksi SAD", again.getReflection());
    }

    @Test
    void aiFailureLeavesEntryUntouchedAndPropagates() {
        int id = journals.create(ALICE, "Judul", LONG_TEXT, TestSupport.TODAY).getId();
        ai.failing = true;
        assertThrows(AiServiceException.class, () -> journals.analyze(ALICE, id, false));
        assertThrows(AiServiceException.class, () -> journals.reflect(ALICE, id, false));
        assertFalse(journals.get(ALICE, id).isAnalyzed());
    }

    @Test
    void deleteRemovesEntry() {
        int id = journals.create(ALICE, "Judul", LONG_TEXT, TestSupport.TODAY).getId();
        journals.delete(ALICE, id);
        assertEquals(0, repo.count());
        assertThrows(EntityNotFoundException.class, () -> journals.get(ALICE, id));
    }

    @Test
    void latestMoodReturnsMostRecentAnalyzedEntry() {
        assertTrue(journals.latestMood(ALICE).isEmpty());
        int older = journals.create(ALICE, "Lama", LONG_TEXT, TestSupport.TODAY.minusDays(3)).getId();
        int newer = journals.create(ALICE, "Baru", LONG_TEXT, TestSupport.TODAY).getId();
        ai.nextMood = Mood.SAD;
        journals.analyze(ALICE, older, false);
        assertEquals(Mood.SAD, journals.latestMood(ALICE).orElseThrow());
        ai.nextMood = Mood.ANGRY;
        journals.analyze(ALICE, newer, false);
        assertEquals(Mood.ANGRY, journals.latestMood(ALICE).orElseThrow());
        assertTrue(journals.latestMood(BOB).isEmpty());
    }

    @Test
    void moodAndDateFilterWorkTogether() {
        int a = journals.create(ALICE, "Satu", LONG_TEXT, TestSupport.TODAY).getId();
        int b = journals.create(ALICE, "Dua", LONG_TEXT, TestSupport.TODAY.minusDays(10)).getId();
        int c = journals.create(ALICE, "Tiga kerja", LONG_TEXT, TestSupport.TODAY.minusDays(1)).getId();
        ai.nextMood = Mood.SAD;
        journals.analyze(ALICE, a, false);
        journals.analyze(ALICE, b, false);
        ai.nextMood = Mood.HAPPY;
        journals.analyze(ALICE, c, false);

        assertEquals(2, journals.list(JournalQuery.forUser(ALICE).withMood(Mood.SAD)).size());
        LocalDate from = TestSupport.TODAY.minusDays(3);
        List<JournalEntry> recentSad = journals.list(
                JournalQuery.forUser(ALICE).withMood(Mood.SAD).withRange(from, TestSupport.TODAY));
        assertEquals(1, recentSad.size());
        assertEquals("Satu", recentSad.get(0).getTitle());
        assertEquals(1, journals.list(JournalQuery.forUser(ALICE).withKeyword("KERJA")).size());
        assertEquals(1, journals.count(JournalQuery.forUser(ALICE).withMood(Mood.HAPPY)));
        // urutan lama dulu + paginasi
        List<JournalEntry> oldest = journals.list(JournalQuery.forUser(ALICE).withNewestFirst(false).withPage(1, 0));
        assertEquals("Dua", oldest.get(0).getTitle());
    }

    @Test
    void rangeReturnsEntriesInclusiveAndAscending() {
        journals.create(ALICE, "Dua", LONG_TEXT, TestSupport.TODAY);
        journals.create(ALICE, "Satu", LONG_TEXT, TestSupport.MONDAY);
        journals.create(ALICE, "Luar", LONG_TEXT, TestSupport.MONDAY.minusDays(1));
        List<JournalEntry> week = journals.range(ALICE, TestSupport.MONDAY, TestSupport.MONDAY.plusDays(6));
        assertEquals(2, week.size());
        assertEquals("Satu", week.get(0).getTitle());
    }
}

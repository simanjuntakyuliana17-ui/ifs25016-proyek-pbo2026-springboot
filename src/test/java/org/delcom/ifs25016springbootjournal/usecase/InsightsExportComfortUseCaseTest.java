package org.delcom.ifs25016springbootjournal.usecase;

import org.delcom.ifs25016springbootjournal.TestSupport;
import org.delcom.ifs25016springbootjournal.TestSupport.FakeAi;
import org.delcom.ifs25016springbootjournal.adapter.repository.inmemory.InMemoryComfortItemRepository;
import org.delcom.ifs25016springbootjournal.adapter.repository.inmemory.InMemoryJournalEntryRepository;
import org.delcom.ifs25016springbootjournal.domain.entity.ComfortItem;
import org.delcom.ifs25016springbootjournal.domain.entity.ComfortKind;
import org.delcom.ifs25016springbootjournal.domain.entity.JournalCategory;
import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.exception.EntityNotFoundException;
import org.delcom.ifs25016springbootjournal.domain.exception.ValidationException;
import org.delcom.ifs25016springbootjournal.domain.model.EntryMeta;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.ExportFile;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.ExportFormat;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.PixelDay;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.StreakInfo;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.TrendReport;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.TriggerStat;
import org.delcom.ifs25016springbootjournal.domain.model.JournalQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InsightsExportComfortUseCaseTest {

    private static final int ALICE = 1;
    private static final int BOB = 2;
    private static final String TEXT = "Catatan harian yang cukup panjang untuk lolos validasi.";

    private InMemoryJournalEntryRepository repo;
    private InMemoryComfortItemRepository comfortRepo;
    private FakeAi ai;
    private JournalUseCase journals;
    private InsightsUseCase insights;
    private ExportUseCase export;
    private ComfortBoxUseCase comfort;

    @BeforeEach
    void setUp() {
        repo = new InMemoryJournalEntryRepository();
        comfortRepo = new InMemoryComfortItemRepository();
        ai = new FakeAi();
        journals = new JournalUseCase(repo, ai, TestSupport.clock());
        insights = new InsightsUseCase(repo, TestSupport.clock());
        export = new ExportUseCase(repo, TestSupport.clock());
        comfort = new ComfortBoxUseCase(comfortRepo, repo, ai, TestSupport.clock());
    }

    private JournalEntry analyzed(int user, int daysAgo, Mood mood) {
        ai.nextMood = mood;
        int id = journals.create(user, "Hari " + daysAgo, TEXT, TestSupport.TODAY.minusDays(daysAgo)).getId();
        return journals.analyze(user, id, true);
    }

    // ---------------- metadata (kategori, tag, pemicu) ----------------

    @Test
    void createStoresNormalizedMetaAndFiltersByCategoryAndTag() {
        JournalEntry e = journals.create(ALICE, "Judul", TEXT, TestSupport.TODAY, new EntryMeta(JournalCategory.WORK,
                List.of(" #Kampus ", "kampus", "Tugas Akhir", " "), List.of("Beban tugas", "beban TUGAS", "Kurang tidur")));
        assertEquals(JournalCategory.WORK, e.getCategory());
        assertEquals(List.of("Kampus", "Tugas Akhir"), e.tagList());
        assertEquals(List.of("Beban tugas", "Kurang tidur"), e.triggerList());
        journals.create(ALICE, "Lain", TEXT, TestSupport.TODAY);

        JournalQuery base = JournalQuery.forUser(ALICE);
        assertEquals(1, journals.list(base.withCategory(JournalCategory.WORK)).size());
        assertEquals(1, journals.list(base.withTag("kampus")).size());
        assertEquals(0, journals.list(base.withTag("tidak-ada")).size());
        assertEquals(List.of("Kampus", "Tugas Akhir"), journals.allTags(ALICE));
        assertTrue(journals.allTags(BOB).isEmpty());
    }

    @Test
    void metaLimitsAreEnforcedAndUpdateKeepsMetaWhenNotGiven() {
        assertThrows(ValidationException.class, () -> journals.create(ALICE, "J", TEXT, TestSupport.TODAY,
                new EntryMeta(null, List.of("x".repeat(31)), List.of())));
        assertThrows(ValidationException.class, () -> journals.create(ALICE, "J", TEXT, TestSupport.TODAY,
                new EntryMeta(null, List.of("1", "2", "3", "4", "5", "6", "7", "8", "9"), List.of())));
        assertThrows(ValidationException.class, () -> journals.create(ALICE, "J", TEXT, TestSupport.TODAY,
                new EntryMeta(null, List.of(), List.of("y".repeat(41)))));

        JournalEntry e = journals.create(ALICE, "J", TEXT, TestSupport.TODAY,
                new EntryMeta(JournalCategory.STUDY, List.of("a"), List.of("Ujian")));
        JournalEntry same = journals.update(ALICE, e.getId(), "J2", TEXT, TestSupport.TODAY);
        assertEquals(JournalCategory.STUDY, same.getCategory());
        assertEquals(List.of("a"), same.tagList());
        JournalEntry changed = journals.update(ALICE, e.getId(), "J2", TEXT, TestSupport.TODAY,
                new EntryMeta(null, List.of(), List.of()));
        assertNull(changed.getCategory());
        assertTrue(changed.tagList().isEmpty());
    }

    // ---------------- tren, pemicu, kategori ----------------

    @Test
    void trendAveragesScoresAndComparesWithPreviousPeriod() {
        analyzed(ALICE, 0, Mood.HAPPY);   // skor 4 (FakeAi)
        analyzed(ALICE, 1, Mood.SAD);
        analyzed(ALICE, 10, Mood.SAD);    // periode sebelumnya untuk 7 hari
        TrendReport t = insights.trend(ALICE, 7);
        assertEquals(7, t.points().size());
        assertEquals(2, t.analyzedEntries());
        assertTrue(Math.abs(4.0 - t.average()) < 0.001);
        assertNotNull(t.deltaVsPrevious());
        assertNotNull(t.bestDay());
        assertEquals(7, t.weekdayAverages().size());
        assertEquals(1L, t.moodCounts().get(Mood.HAPPY));
        assertNull(insights.trend(BOB, 7).average());
        assertNull(insights.trend(BOB, 7).deltaVsPrevious());
        assertEquals(1, insights.trend(ALICE, 0).days());
    }

    @Test
    void trendMarksBestAndHardestDayOnlyWhenTheyDiffer() {
        analyzed(ALICE, 0, Mood.HAPPY);
        TrendReport single = insights.trend(ALICE, 7);
        assertNotNull(single.bestDay());
        assertNull(single.hardestDay());
        JournalEntry low = analyzed(ALICE, 2, Mood.SAD);
        low.setMoodScore(1);
        repo.save(low);
        TrendReport two = insights.trend(ALICE, 7);
        assertEquals(TestSupport.TODAY, two.bestDay());
        assertEquals(TestSupport.TODAY.minusDays(2), two.hardestDay());
    }

    @Test
    void triggerAndCategoryStats() {
        JournalEntry a = journals.create(ALICE, "A", TEXT, TestSupport.TODAY, new EntryMeta(JournalCategory.WORK, List.of(), List.of("Lembur")));
        JournalEntry b = journals.create(ALICE, "B", TEXT, TestSupport.TODAY.minusDays(1), new EntryMeta(JournalCategory.WORK, List.of(), List.of("lembur")));
        ai.nextMood = Mood.ANXIOUS;
        journals.analyze(ALICE, a.getId(), true);
        journals.analyze(ALICE, b.getId(), true);
        List<TriggerStat> stats = insights.triggers(ALICE, 30);
        assertTrue("Lembur".equalsIgnoreCase(stats.get(0).trigger()));
        assertEquals(2, stats.get(0).count());
        assertEquals(Mood.ANXIOUS, stats.get(0).dominantMood());
        assertTrue(stats.stream().anyMatch(s -> s.trigger().equals("Pemicu AI")));
        assertEquals(1, insights.categories(ALICE, 30).size());
        assertEquals(2, insights.categories(ALICE, 30).get(0).count());
        journals.create(ALICE, "Tanpa kategori", TEXT, TestSupport.TODAY);
        assertTrue(insights.triggers(BOB, 30).isEmpty());
        assertTrue(insights.categories(BOB, 30).isEmpty());
    }

    // ---------------- streak ----------------

    @Test
    void streakCountsConsecutiveDaysAndSurvivesUntilEndOfToday() {
        StreakInfo none = insights.streak(ALICE);
        assertEquals(0, none.current());
        assertFalse(none.wroteToday());

        journals.create(ALICE, "1", TEXT, TestSupport.TODAY.minusDays(1));
        journals.create(ALICE, "2", TEXT, TestSupport.TODAY.minusDays(2));
        journals.create(ALICE, "3", TEXT, TestSupport.TODAY.minusDays(5));
        journals.create(ALICE, "4", TEXT, TestSupport.TODAY.minusDays(6));
        journals.create(ALICE, "5", TEXT, TestSupport.TODAY.minusDays(7));
        StreakInfo yesterdayOnly = insights.streak(ALICE);
        assertEquals(2, yesterdayOnly.current());
        assertFalse(yesterdayOnly.wroteToday());
        assertEquals(3, yesterdayOnly.longest());
        assertEquals(5, yesterdayOnly.totalDays());
        assertEquals(7, yesterdayOnly.last7().size());

        journals.create(ALICE, "hari ini", TEXT, TestSupport.TODAY);
        StreakInfo today = insights.streak(ALICE);
        assertEquals(3, today.current());
        assertTrue(today.wroteToday());
        assertTrue(today.last7().get(6));
        assertFalse(today.last7().get(3));
    }

    // ---------------- year in pixels ----------------

    @Test
    void yearPixelsPicksMostFrequentMoodPerDay() {
        analyzed(ALICE, 0, Mood.HAPPY);
        analyzed(ALICE, 0, Mood.SAD);
        analyzed(ALICE, 0, Mood.SAD);
        analyzed(ALICE, 3, Mood.CALM);
        journals.create(ALICE, "belum dianalisis", TEXT, TestSupport.TODAY.minusDays(4));
        Map<LocalDate, PixelDay> px = insights.yearPixels(ALICE, 2026);
        assertEquals(2, px.size());
        assertEquals(Mood.SAD, px.get(TestSupport.TODAY).mood());
        assertEquals(3, px.get(TestSupport.TODAY).entries());
        assertEquals(Mood.CALM, px.get(TestSupport.TODAY.minusDays(3)).mood());
        assertTrue(insights.yearPixels(ALICE, 2025).isEmpty());
        assertTrue(insights.yearPixels(BOB, 2026).isEmpty());
    }

    // ---------------- ekspor ----------------

    @Test
    void exportCsvQuotesCellsAndNeutralizesFormulas() {
        JournalEntry e = journals.create(ALICE, "=HYPERLINK(\"x\")", "Isi \"berkutip\", dengan koma\nbaris dua panjang.",
                TestSupport.TODAY, new EntryMeta(JournalCategory.PERSONAL, List.of("a"), List.of("Keluarga")));
        journals.analyze(ALICE, e.getId(), true);
        ExportFile f = export.export(ALICE, ExportFormat.CSV, null, null);
        String csv = new String(f.content(), StandardCharsets.UTF_8);
        assertTrue(csv.startsWith("﻿tanggal,judul"));
        assertTrue(csv.contains("\"'=HYPERLINK(\"\"x\"\")\""));
        assertTrue(csv.contains("\"Isi \"\"berkutip\"\", dengan koma\nbaris dua panjang.\""));
        assertTrue(csv.contains("HAPPY"));
        assertEquals("refleksiku-2026-12-08.csv", f.filename());
        assertEquals("text/csv", f.mime());
        assertEquals(1, f.entryCount());
        assertEquals("\"\"", ExportUseCase.cell(null));
        assertEquals("\"'-1\"", ExportUseCase.cell("-1"));
    }

    @Test
    void exportJsonAndMarkdownContainEntryDetails() {
        JournalEntry e = journals.create(ALICE, "Judul \\ \"q\"", "Isi\ttab dan\rcr serta \u0001 kontrol.",
                TestSupport.TODAY, new EntryMeta(JournalCategory.HOBBY, List.of("Pantai Indah"), List.of("Liburan")));
        journals.analyze(ALICE, e.getId(), true);
        journals.create(ALICE, "Belum", TEXT, TestSupport.TODAY.minusDays(1));
        String json = new String(export.export(ALICE, ExportFormat.JSON, null, null).content(), StandardCharsets.UTF_8);
        assertTrue(json.startsWith("["));
        assertTrue(json.contains("\"mood\":\"HAPPY\""));
        assertTrue(json.contains("\"mood\":null"));
        assertTrue(json.contains("\"category\":\"HOBBY\""));
        assertTrue(json.contains("\\\\"));
        assertTrue(json.contains("\\u0001"));
        assertTrue(json.contains("\"reflection\":null") || json.contains("\"reflection\":\"refleksi"));
        String md = new String(export.export(ALICE, ExportFormat.MARKDOWN, null, null).content(), StandardCharsets.UTF_8);
        assertTrue(md.contains("# Jurnal RefleksiKu"));
        assertTrue(md.contains("#Pantai-Indah"));
        assertTrue(md.contains("**Mood:** HAPPY"));
        assertTrue(md.contains("**Pemicu:**"));
        assertTrue(md.contains("**Kategori:**"));
        assertTrue(md.contains("> **Analisis AI:**"));
        assertTrue(md.contains("> **Refleksi:**"));
    }

    @Test
    void exportValidatesInputAndOnlyIncludesOwnEntriesInRange() {
        journals.create(ALICE, "Alice", TEXT, TestSupport.TODAY);
        journals.create(ALICE, "Lama", TEXT, TestSupport.TODAY.minusDays(30));
        journals.create(BOB, "Bob", TEXT, TestSupport.TODAY);
        assertThrows(ValidationException.class, () -> export.export(ALICE, null, null, null));
        assertThrows(ValidationException.class, () -> export.export(ALICE, ExportFormat.CSV, TestSupport.TODAY, TestSupport.TODAY.minusDays(1)));
        assertThrows(ValidationException.class, () -> export.export(99, ExportFormat.CSV, null, null));
        assertEquals(1, export.export(ALICE, ExportFormat.JSON, TestSupport.TODAY.minusDays(7), TestSupport.TODAY).entryCount());
        assertEquals(2, export.export(ALICE, ExportFormat.JSON, null, TestSupport.TODAY).entryCount());
        assertEquals("md", ExportFormat.MARKDOWN.extension());
        assertEquals("application/json", ExportFormat.JSON.mime());
    }

    // ---------------- kotak P3K ----------------

    @Test
    void comfortItemsCrudAndOwnership() {
        ComfortItem a = comfort.add(ALICE, ComfortKind.QUOTE, "  Pengingat ", " Kamu cukup. ", null);
        ComfortItem sad = comfort.add(ALICE, null, "Lagu", "", Mood.SAD);
        comfort.add(ALICE, ComfortKind.PERSON, "Ibu", "0812", Mood.ANGRY);
        comfort.add(BOB, ComfortKind.OTHER, "Milik Bob", "", null);
        assertEquals("Pengingat", a.getTitle());
        assertEquals("Kamu cukup.", a.getContent());
        assertEquals(ComfortKind.OTHER, sad.getKind());
        assertEquals(3, comfort.list(ALICE).size());

        List<ComfortItem> forSad = comfort.forMood(ALICE, Mood.SAD);
        assertEquals(2, forSad.size());
        assertEquals("Lagu", forSad.get(0).getTitle());
        assertEquals(3, comfort.forMood(ALICE, null).size());

        assertThrows(EntityNotFoundException.class, () -> comfort.delete(ALICE, comfort.list(BOB).get(0).getId()));
        comfort.delete(ALICE, a.getId());
        assertEquals(2, comfort.list(ALICE).size());
        assertEquals(1, comfortRepo.deleteByUserId(ALICE) > 0 ? 1 : 0);
        assertTrue(comfort.list(ALICE).isEmpty());
    }

    @Test
    void comfortItemValidation() {
        assertThrows(ValidationException.class, () -> comfort.add(ALICE, ComfortKind.QUOTE, " ", "x", null));
        assertThrows(ValidationException.class, () -> comfort.add(ALICE, ComfortKind.QUOTE, null, "x", null));
        assertThrows(ValidationException.class, () -> comfort.add(ALICE, ComfortKind.QUOTE, "t".repeat(81), "x", null));
        assertThrows(ValidationException.class, () -> comfort.add(ALICE, ComfortKind.QUOTE, "t", "c".repeat(601), null));
        for (int i = 0; i < ComfortBoxUseCase.MAX_ITEMS; i++) {
            comfort.add(ALICE, ComfortKind.QUOTE, "t" + i, null, null);
        }
        assertThrows(ValidationException.class, () -> comfort.add(ALICE, ComfortKind.QUOTE, "lagi", "x", null));
    }

    @Test
    void saveEntryAsMemoryCopiesOwnEntryOnly() {
        JournalEntry e = journals.create(ALICE, "Hari indah " + "j".repeat(100), TEXT + " " + "z".repeat(700), TestSupport.TODAY);
        ComfortItem m = comfort.saveEntryAsMemory(ALICE, e.getId());
        assertEquals(ComfortKind.MEMORY, m.getKind());
        assertEquals(ComfortBoxUseCase.MAX_TITLE, m.getTitle().length());
        assertEquals(ComfortBoxUseCase.MAX_CONTENT, m.getContent().length());
        assertTrue(m.getContent().endsWith("…"));
        assertThrows(EntityNotFoundException.class, () -> comfort.saveEntryAsMemory(BOB, e.getId()));
        assertThrows(EntityNotFoundException.class, () -> comfort.saveEntryAsMemory(ALICE, 999));
        JournalEntry shortOne = journals.create(ALICE, "Pendek", TEXT, TestSupport.TODAY);
        assertEquals(TEXT, comfort.saveEntryAsMemory(ALICE, shortOne.getId()).getContent());
    }

    @Test
    void techniquesAndComfortNote() {
        for (Mood m : Mood.values()) {
            assertFalse(comfort.techniques(m).isEmpty());
            assertFalse(comfort.techniques(m).get(0).steps().isEmpty());
        }
        assertFalse(comfort.techniques(null).isEmpty());

        journals.create(ALICE, "A", TEXT, TestSupport.TODAY);
        journals.create(ALICE, "B", TEXT + " " + "q".repeat(400), TestSupport.TODAY.minusDays(1));
        assertEquals("pesan SAD 2", comfort.comfortNote(ALICE, Mood.SAD, null).message());
        assertEquals("pesan SAD 0", comfort.comfortNote(BOB, Mood.SAD, "  cerita ").message());
        assertThrows(ValidationException.class, () -> comfort.comfortNote(ALICE, null, "x"));
        assertThrows(ValidationException.class, () -> comfort.comfortNote(ALICE, Mood.SAD, "x".repeat(501)));
    }

    @Test
    void profileReminderIsStoredAndValidated() {
        var users = new org.delcom.ifs25016springbootjournal.adapter.repository.inmemory.InMemoryUserRepository();
        var u = new org.delcom.ifs25016springbootjournal.domain.entity.User();
        u.setUsername("a");
        u.setFullName("Alice");
        u.setPasswordHash("h");
        u.setRole(org.delcom.ifs25016springbootjournal.domain.entity.Role.USER);
        u.setCreatedAt(java.time.LocalDateTime.now());
        int id = users.save(u).getId();
        ProfileUseCase profile = new ProfileUseCase(users, new TestSupport.FakeHasher(), new TestSupport.FakeStorage());
        assertFalse(users.findById(id).orElseThrow().isReminderEnabled());
        assertEquals(java.time.LocalTime.of(20, 0), users.findById(id).orElseThrow().getReminderTime());
        assertThrows(ValidationException.class, () -> profile.updateReminder(id, true, null));
        var saved = profile.updateReminder(id, true, java.time.LocalTime.of(7, 30));
        assertTrue(saved.isReminderEnabled());
        assertEquals(java.time.LocalTime.of(7, 30), users.findById(id).orElseThrow().getReminderTime());
        var off = profile.updateReminder(id, false, null);
        assertFalse(off.isReminderEnabled());
        assertEquals(java.time.LocalTime.of(7, 30), off.getReminderTime());
    }
}

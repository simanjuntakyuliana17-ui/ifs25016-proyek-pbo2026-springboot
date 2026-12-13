package org.delcom.ifs25016springbootjournal.usecase;

import org.delcom.ifs25016springbootjournal.TestSupport;
import org.delcom.ifs25016springbootjournal.adapter.repository.inmemory.*;
import org.delcom.ifs25016springbootjournal.domain.entity.*;
import org.delcom.ifs25016springbootjournal.domain.exception.*;
import org.delcom.ifs25016springbootjournal.domain.model.*;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Cabang yang jarang terjadi pada use case: input kosong, data seri, dan jurnal belum dianalisis. */
class UseCaseEdgeCaseTest {

    private final InMemoryJournalEntryRepository entries = new InMemoryJournalEntryRepository();
    private final InMemoryUserRepository users = new InMemoryUserRepository();
    private final InMemoryMoodSummaryRepository summaries = new InMemoryMoodSummaryRepository();
    private final TestSupport.FakeAi ai = new TestSupport.FakeAi();
    private final TestSupport.FakeStorage storage = new TestSupport.FakeStorage();
    private final JournalUseCase journals = new JournalUseCase(entries, ai, TestSupport.clock());

    private JournalEntry entry(int userId, LocalDate date, Mood mood, String content) {
        JournalEntry e = new JournalEntry();
        e.setUserId(userId);
        e.setTitle("Judul");
        e.setContent(content);
        e.setEntryDate(date);
        e.setMood(mood);
        e.setCreatedAt(LocalDateTime.now());
        e.setUpdatedAt(LocalDateTime.now());
        return entries.save(e);
    }

    private User user(String name, Role role) {
        return users.save(new User(name, "hash:rahasia123", "Nama " + name, role, LocalDateTime.now()));
    }

    @Test
    void hashingRejectsUnknownAlgorithm() {
        assertEquals(64, Hashing.sha256("a").length());
        assertThrows(IllegalStateException.class, () -> Hashing.digest("TIDAK-ADA", "a"));
    }

    @Test
    void journalAnalysisAndReflectionAreCachedUnlessForced() {
        JournalEntry e = journals.create(1, "Judul", "Isi jurnal yang cukup panjang", TestSupport.TODAY, null);
        journals.analyze(1, e.getId(), false);
        journals.analyze(1, e.getId(), false);
        assertEquals(1, ai.moodCalls);
        journals.analyze(1, e.getId(), true);
        assertEquals(2, ai.moodCalls);
        journals.reflect(1, e.getId(), false);
        assertEquals(0, ai.reflectCalls);
        journals.reflect(1, e.getId(), true);
        assertEquals(1, ai.reflectCalls);

        JournalEntry stored = entries.findById(e.getId()).orElseThrow();
        stored.setAnalyzedAt(null);
        stored.setReflection(null);
        entries.save(stored);
        assertNotNull(journals.reflect(1, e.getId(), false).getReflectedAt());
        assertThrows(DomainException.class, () -> journals.get(2, e.getId()));

        stored = entries.findById(e.getId()).orElseThrow();
        stored.setContentHash("sidik-jari-lama");
        entries.save(stored);
        int before = ai.moodCalls;
        journals.analyze(1, e.getId(), false);
        assertEquals(before + 1, ai.moodCalls);

        JournalEntry orphan = entries.save(entry(1, TestSupport.TODAY, null, "tanpa pemilik"));
        orphan.setUserId(null);
        entries.save(orphan);
        assertThrows(DomainException.class, () -> journals.get(1, orphan.getId()));
    }

    @Test
    void tagsAreRankedByUseThenName() {
        journals.create(1, "Satu", "Isi jurnal pertama", TestSupport.TODAY,
                new EntryMeta(null, List.of("b", "#", "c"), List.of()));
        journals.create(1, "Dua", "Isi jurnal kedua", TestSupport.TODAY,
                new EntryMeta(null, List.of("c", "a"), List.of()));
        assertEquals(List.of("c", "a", "b"), journals.allTags(1));
        assertEquals(List.of("x"), JournalUseCase.normalize(Arrays.asList(null, " x "), 5, 10, "Tag", false));
    }

    @Test
    void profileAndRegistrationValidateNameLength() {
        ProfileUseCase profile = new ProfileUseCase(users, new TestSupport.FakeHasher(), storage);
        AuthUseCase auth = new AuthUseCase(users, new TestSupport.FakeHasher(), TestSupport.clock());
        User u = user("rina", Role.USER);
        String tooLong = "a".repeat(101);
        assertThrows(ValidationException.class, () -> profile.updateProfile(u.getId(), null, null));
        assertThrows(ValidationException.class, () -> profile.updateProfile(u.getId(), tooLong, null));
        assertEquals("Rina Baru", profile.updateProfile(u.getId(), "Rina Baru", null).getFullName());
        assertThrows(ValidationException.class, () -> auth.register("budi", tooLong, "rahasia123"));
        assertThrows(ValidationException.class, () -> auth.register("budi", null, "rahasia123"));
    }

    @Test
    void adminActionsWorkForActorWithoutIdAndUserWithoutPhoto() {
        AdminUseCase admin = new AdminUseCase(users, entries, summaries, storage);
        User actor = new User("root", "h", "Root", Role.ADMIN, LocalDateTime.now());
        User target = user("budi", Role.USER);
        assertEquals(Role.ADMIN, admin.changeRole(actor, target.getId(), Role.ADMIN).getRole());
        admin.deleteUser(actor, target.getId());
        assertTrue(users.findById(target.getId()).isEmpty());
        assertTrue(storage.deleted.isEmpty());
    }

    @Test
    void insightsSortTriggersAndCategoriesAndSkipUnanalyzed() {
        InsightsUseCase insights = new InsightsUseCase(entries, TestSupport.clock());
        LocalDate today = TestSupport.TODAY;
        JournalEntry a = entry(1, today, Mood.HAPPY, "satu");
        a.setTriggers("Tidur\nKampus");
        a.setCategory(JournalCategory.WORK);
        entries.save(a);
        JournalEntry b = entry(1, today, Mood.SAD, "dua");
        b.setTriggers("Kampus\nAyah");
        b.setCategory(JournalCategory.STUDY);
        entries.save(b);
        JournalEntry c = entry(1, today, Mood.SAD, "tiga");
        c.setCategory(JournalCategory.STUDY);
        entries.save(c);
        entry(1, today, Mood.CALM, "tanpa kategori");
        entry(1, today, null, "belum dianalisis");

        assertEquals(List.of("Kampus", "Ayah", "Tidur"),
                insights.triggers(1, 7).stream().map(Insights.TriggerStat::trigger).toList());
        assertEquals(2, insights.categories(1, 7).get(0).count());
        assertEquals(Mood.SAD, insights.yearPixels(1, today.getYear()).get(today).mood());
    }

    @Test
    void dashboardShowsFiveLatestEntries() {
        DashboardUseCase dashboard = new DashboardUseCase(entries, summaries, TestSupport.clock());
        for (int i = 0; i < 6; i++) {
            entry(1, TestSupport.TODAY.minusDays(i), i % 2 == 0 ? Mood.CALM : null, "isi " + i);
        }
        assertEquals(6, dashboard.load(1).totalEntries());
    }

    @Test
    void exportHandlesOpenRangesAndMissingValues() {
        ExportUseCase export = new ExportUseCase(entries, TestSupport.clock());
        JournalEntry plain = entry(1, TestSupport.TODAY, null, "a\u0001\n\r\t\"\\");
        plain.setTitle("Polos");
        entries.save(plain);
        JournalEntry full = entry(1, TestSupport.TODAY, Mood.HAPPY, "isi");
        full.setCategory(JournalCategory.WORK);
        full.setTags("tag satu");
        full.setTriggers("Kampus");
        full.setMoodReason("alasan");
        full.setReflection("refleksi");
        entries.save(full);

        for (Insights.ExportFormat format : Insights.ExportFormat.values()) {
            assertEquals(2, export.export(1, format, null, null).entryCount());
            assertEquals(2, export.export(1, format, TestSupport.TODAY, null).entryCount());
            assertEquals(2, export.export(1, format, null, TestSupport.TODAY).entryCount());
            assertEquals(2, export.export(1, format, TestSupport.TODAY, TestSupport.TODAY).entryCount());
        }
        full.setTitle(null);
        assertTrue(ExportUseCase.markdown(List.of(full)).contains("## "));
    }

    @Test
    void weeklySummaryClipsLongEntriesAndBreaksTiesByLatestMood() {
        WeeklySummaryUseCase weekly = new WeeklySummaryUseCase(entries, summaries, journals, ai, TestSupport.clock());
        journals.create(1, "Panjang", "kata ".repeat(200), TestSupport.MONDAY, null);
        ai.nextMood = Mood.HAPPY;
        MoodSummary first = weekly.generate(1, TestSupport.MONDAY, false);
        assertEquals(Mood.HAPPY, first.countsMap().keySet().iterator().next());

        JournalEntry later = journals.create(1, "Kedua", "Isi jurnal kedua", TestSupport.TODAY, null);
        ai.nextMood = Mood.SAD;
        journals.analyze(1, later.getId(), false);
        assertEquals(2, weekly.generate(1, TestSupport.MONDAY, true).countsMap().size());

        // mood terbaru (SAD) muncul sekali, sedangkan HAPPY dua kali: HAPPY yang dominan
        ai.nextMood = Mood.HAPPY;
        journals.create(1, "Ketiga", "Isi jurnal ketiga", TestSupport.MONDAY, null);
        assertEquals(Mood.HAPPY, weekly.generate(1, TestSupport.MONDAY, true).getDominantMood());
    }
}

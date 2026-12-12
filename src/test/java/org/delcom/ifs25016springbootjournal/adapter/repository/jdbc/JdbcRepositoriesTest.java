package org.delcom.ifs25016springbootjournal.adapter.repository.jdbc;

import org.delcom.ifs25016springbootjournal.domain.entity.ComfortItem;
import org.delcom.ifs25016springbootjournal.domain.entity.ComfortKind;
import org.delcom.ifs25016springbootjournal.domain.entity.JournalCategory;
import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.entity.MoodSummary;
import org.delcom.ifs25016springbootjournal.domain.entity.Role;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.domain.exception.PersistenceException;
import org.delcom.ifs25016springbootjournal.domain.model.JournalQuery;
import org.delcom.ifs25016springbootjournal.domain.repository.IJournalEntryRepository;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Menguji SQL sungguhan di H2 (MODE=PostgreSQL). Tiap test memakai database memori baru. */
class JdbcRepositoriesTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 8, 10, 0);

    private JdbcDataSource ds;
    private JdbcUserRepository users;
    private JdbcJournalEntryRepository entries;
    private JdbcMoodSummaryRepository summaries;

    @BeforeEach
    void setUp() {
        ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        new SchemaInitializer(ds).initialize();
        new SchemaInitializer(ds).initialize(); // idempoten
        users = new JdbcUserRepository(ds);
        entries = new JdbcJournalEntryRepository(ds);
        summaries = new JdbcMoodSummaryRepository(ds);
    }

    private User user(String username) {
        return users.save(new User(username, "hash", "Nama " + username, Role.USER, NOW));
    }

    private JournalEntry entry(int userId, String title, String content, LocalDate date, Mood mood) {
        JournalEntry e = new JournalEntry();
        e.setUserId(userId);
        e.setTitle(title);
        e.setContent(content);
        e.setEntryDate(date);
        e.setMood(mood);
        e.setCreatedAt(NOW);
        e.setUpdatedAt(NOW);
        return entries.save(e);
    }

    @Test
    void userCrudAndLookup() {
        User u = user("budi");
        assertNotNull(u.getId());
        assertEquals("budi", users.findByUsername("budi").orElseThrow().getUsername());
        assertTrue(users.findByUsername("tidak-ada").isEmpty());

        u.setFullName("Budi Baru");
        u.setPhotoPath("/uploads/profile/a.png");
        users.save(u);
        User loaded = users.findById(u.getId()).orElseThrow();
        assertEquals("Budi Baru", loaded.getFullName());
        assertEquals("/uploads/profile/a.png", loaded.getPhotoPath());

        user("sari");
        assertEquals(2, users.count());
        assertEquals(2, users.findAll().size());
        assertTrue(users.deleteById(u.getId()));
        assertFalse(users.deleteById(u.getId()));
        assertTrue(users.findById(u.getId()).isEmpty());
    }

    @Test
    void duplicateUsernameIsWrappedAsPersistenceException() {
        user("dup");
        assertThrows(PersistenceException.class, () -> user("dup"));
    }

    @Test
    void searchFiltersOnlyOwnEntriesByMoodDateAndKeyword() {
        User a = user("a");
        User b = user("b");
        entry(a.getId(), "Senin cerah", "Hari ini senang sekali", LocalDate.of(2026, 12, 7), Mood.HAPPY);
        entry(a.getId(), "Selasa mendung", "Cemas soal ujian 100%", LocalDate.of(2026, 12, 8), Mood.ANXIOUS);
        entry(a.getId(), "Tanpa analisis", "Belum dianalisis", LocalDate.of(2026, 12, 1), null);
        entry(b.getId(), "Milik B", "Tidak boleh terlihat oleh A", LocalDate.of(2026, 12, 8), Mood.SAD);

        JournalQuery all = JournalQuery.forUser(a.getId());
        assertEquals(3, entries.count(all));
        assertEquals(List.of("Selasa mendung", "Senin cerah", "Tanpa analisis"),
                entries.search(all).stream().map(JournalEntry::getTitle).toList());
        assertEquals("Tanpa analisis", entries.search(all.withNewestFirst(false)).get(0).getTitle());

        assertEquals(1, entries.count(all.withMood(Mood.HAPPY)));
        assertEquals(1, entries.count(all.withRange(LocalDate.of(2026, 12, 8), null)));
        assertEquals(2, entries.count(all.withRange(null, LocalDate.of(2026, 12, 7))));
        assertEquals(1, entries.count(all.withKeyword("ujian")));
        assertEquals(1, entries.count(all.withKeyword("100%")), "karakter % harus di-escape");
        assertEquals(0, entries.count(all.withKeyword("_")), "karakter _ harus di-escape");
        assertEquals(2, entries.search(all.withPage(2, 0)).size());
        assertEquals(1, entries.search(all.withPage(2, 2)).size());
    }

    @Test
    void rangeCountsDatesAndDistribution() {
        User a = user("a");
        entry(a.getId(), "1", "isi satu", LocalDate.of(2026, 12, 7), Mood.HAPPY);
        entry(a.getId(), "2", "isi dua", LocalDate.of(2026, 12, 7), Mood.HAPPY);
        entry(a.getId(), "3", "isi tiga", LocalDate.of(2026, 12, 8), Mood.SAD);
        entry(a.getId(), "4", "isi empat", LocalDate.of(2026, 12, 9), null);

        assertEquals(4, entries.countByUser(a.getId()));
        assertEquals(3, entries.findByUserAndDateRange(a.getId(), LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 8)).size());
        assertEquals(List.of(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 8), LocalDate.of(2026, 12, 9)),
                entries.findEntryDates(a.getId(), LocalDate.of(2026, 12, 1)).stream().sorted().distinct().toList());

        Map<Mood, Long> dist = entries.moodDistribution(a.getId(), IJournalEntryRepository.EARLIEST, IJournalEntryRepository.LATEST);
        assertEquals(2L, dist.get(Mood.HAPPY));
        assertEquals(1L, dist.get(Mood.SAD));
        assertFalse(dist.containsKey(Mood.ANGRY));
    }

    @Test
    void updateKeepsAnalysisFieldsAndDeleteByUserRemovesAll() {
        User a = user("a");
        JournalEntry e = entry(a.getId(), "Judul", "Isi jurnal panjang", LocalDate.of(2026, 12, 8), Mood.CALM);
        e.setMoodConfidence(80);
        e.setMoodKeywords("tenang\nsantai");
        e.setReflection("Refleksi");
        e.setAnalyzedAt(NOW);
        entries.save(e);
        JournalEntry loaded = entries.findById(e.getId()).orElseThrow();
        assertEquals(80, loaded.getMoodConfidence());
        assertEquals(List.of("tenang", "santai"), loaded.keywordList());
        assertEquals("Refleksi", loaded.getReflection());

        assertEquals(1, entries.deleteByUserId(a.getId()));
        assertEquals(0, entries.countByUser(a.getId()));
    }

    @Test
    void summaryRoundTripLatestAndCascadeDelete() {
        User a = user("a");
        MoodSummary old = summary(a.getId(), LocalDate.of(2026, 11, 30));
        MoodSummary recent = summary(a.getId(), LocalDate.of(2026, 12, 7));
        assertEquals(recent.getId(), summaries.findLatestByUser(a.getId()).orElseThrow().getId());
        assertEquals(old.getId(), summaries.findByUserAndWeekStart(a.getId(), LocalDate.of(2026, 11, 30)).orElseThrow().getId());
        assertTrue(summaries.findByUserAndWeekStart(a.getId(), LocalDate.of(2020, 1, 6)).isEmpty());
        assertEquals(2, summaries.deleteByUserId(a.getId()));
        assertTrue(summaries.findLatestByUser(a.getId()).isEmpty());
    }

    @Test
    void newEntryFieldsRoundTripAndFilterByCategoryAndTag() {
        User u = user("tagger");
        JournalEntry e = entry(u.getId(), "Kerja", "Banyak kerjaan hari ini.", LocalDate.of(2026, 12, 8), Mood.ANXIOUS);
        e.setMoodScore(2);
        e.setCategory(JournalCategory.WORK);
        e.setTags("Kampus\nTugas_Akhir");
        e.setTriggers("Lembur");
        e.setAiTriggers("Beban tugas");
        e.setReflectionAffirmation("Cukup.");
        JournalEntry saved = entries.save(e);
        entry(u.getId(), "Lain", "Hari biasa saja.", LocalDate.of(2026, 12, 7), Mood.CALM);
        entries.save(entry(u.getId(), "Tanpa", "Tanpa metadata sama sekali.", LocalDate.of(2026, 12, 6), Mood.CALM));

        JournalEntry loaded = entries.findById(saved.getId()).orElseThrow();
        assertEquals(2, loaded.getMoodScore());
        assertEquals(JournalCategory.WORK, loaded.getCategory());
        assertEquals(List.of("Kampus", "Tugas_Akhir"), loaded.tagList());
        assertEquals(List.of("Lembur", "Beban tugas"), loaded.allTriggers());
        assertEquals("Cukup.", loaded.getReflectionAffirmation());

        JournalQuery base = JournalQuery.forUser(u.getId());
        assertEquals(1, entries.count(base.withCategory(JournalCategory.WORK)));
        assertEquals(1, entries.count(base.withTag("kampus")));
        assertEquals(1, entries.count(base.withTag("Tugas_Akhir")));
        assertEquals(0, entries.count(base.withTag("Tugas")));
        assertEquals(0, entries.count(base.withTag("100%")));
        assertEquals(1, entries.search(base.withTag("kampus").withCategory(JournalCategory.WORK)).size());
    }

    @Test
    void userReminderFieldsRoundTrip() {
        User u = user("reminder");
        assertFalse(users.findById(u.getId()).orElseThrow().isReminderEnabled());
        assertEquals(java.time.LocalTime.of(20, 0), users.findById(u.getId()).orElseThrow().getReminderTime());
        u.setReminderEnabled(true);
        u.setReminderTime(java.time.LocalTime.of(6, 45));
        users.save(u);
        User again = users.findById(u.getId()).orElseThrow();
        assertTrue(again.isReminderEnabled());
        assertEquals(java.time.LocalTime.of(6, 45), again.getReminderTime());
    }

    @Test
    void comfortItemsRoundTripOrderAndDelete() {
        User a = user("ca");
        User b = user("cb");
        JdbcComfortItemRepository repo = new JdbcComfortItemRepository(ds);
        ComfortItem item = new ComfortItem();
        item.setUserId(a.getId());
        item.setKind(ComfortKind.MUSIC);
        item.setTitle("Lagu");
        item.setContent("Playlist santai");
        item.setForMood(Mood.SAD);
        item.setCreatedAt(NOW);
        ComfortItem saved = repo.save(item);
        ComfortItem general = new ComfortItem();
        general.setUserId(a.getId());
        general.setKind(ComfortKind.QUOTE);
        general.setTitle("Kata");
        general.setCreatedAt(NOW.plusMinutes(1));
        repo.save(general);
        ComfortItem other = new ComfortItem();
        other.setUserId(b.getId());
        other.setKind(ComfortKind.OTHER);
        other.setTitle("Milik B");
        other.setCreatedAt(NOW);
        repo.save(other);

        List<ComfortItem> mine = repo.findByUser(a.getId());
        assertEquals(2, mine.size());
        assertEquals("Kata", mine.get(0).getTitle());
        ComfortItem loaded = repo.findById(saved.getId()).orElseThrow();
        assertEquals(ComfortKind.MUSIC, loaded.getKind());
        assertEquals(Mood.SAD, loaded.getForMood());
        assertEquals("Playlist santai", loaded.getContent());
        assertEquals(2, repo.deleteByUserId(a.getId()));
        assertTrue(repo.findByUser(a.getId()).isEmpty());
        assertEquals(1, repo.findByUser(b.getId()).size());
    }

    @Test
    void escapeLikeEscapesWildcards() {
        assertEquals("a!%b!_c\\d!!", JdbcJournalEntryRepository.escapeLike("a%b_c\\d!"));
    }

    @Test
    void brokenDataSourceSurfacesAsPersistenceException() {
        JdbcDataSource broken = new JdbcDataSource();
        broken.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=PostgreSQL"); // tanpa skema
        assertThrows(PersistenceException.class, () -> new JdbcUserRepository(broken).findAll());
        assertThrows(PersistenceException.class, () -> new JdbcJournalEntryRepository(broken).countByUser(1));
        assertThrows(PersistenceException.class, () -> new JdbcMoodSummaryRepository(broken).findLatestByUser(1));
    }

    private MoodSummary summary(int userId, LocalDate start) {
        MoodSummary s = new MoodSummary();
        s.setUserId(userId);
        s.setWeekStart(start);
        s.setWeekEnd(start.plusDays(6));
        s.setDominantMood(Mood.CALM);
        s.setEntryCount(2);
        s.setMoodCounts(MoodSummary.encodeCounts(Map.of(Mood.CALM, 2L)));
        s.setSummary("Ringkasan");
        s.setHighlights("a|b");
        s.setAdvice("Saran");
        s.setSourceHash("hash");
        s.setCreatedAt(NOW);
        return summaries.save(s);
    }
}

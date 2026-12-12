package org.delcom.ifs25016springbootjournal.adapter;

import org.delcom.ifs25016springbootjournal.adapter.presenter.DateFormatter;
import org.delcom.ifs25016springbootjournal.adapter.presenter.MoodPresenter;
import org.delcom.ifs25016springbootjournal.adapter.presenter.TextUtils;
import org.delcom.ifs25016springbootjournal.adapter.repository.inmemory.InMemoryJournalEntryRepository;
import org.delcom.ifs25016springbootjournal.adapter.repository.inmemory.InMemoryMoodSummaryRepository;
import org.delcom.ifs25016springbootjournal.adapter.repository.inmemory.InMemoryUserRepository;
import org.delcom.ifs25016springbootjournal.adapter.storage.LocalFileStorage;
import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.entity.MoodSummary;
import org.delcom.ifs25016springbootjournal.domain.entity.Role;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.domain.exception.ValidationException;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdapterSupportTest {

    // ---------------- presenter ----------------

    @Test
    void moodPresenterCoversEveryMood() {
        for (Mood m : Mood.values()) {
            assertFalse(MoodPresenter.label(m).isBlank());
            assertFalse(MoodPresenter.emoji(m).isBlank());
            assertFalse(MoodPresenter.headline(m).isBlank());
            assertEquals("mood-" + m.name().toLowerCase(), MoodPresenter.cssClass(m));
            assertEquals(m.name().toLowerCase(), MoodPresenter.themeKey(m));
        }
        assertEquals("neutral", MoodPresenter.themeKey(null));
        assertEquals("mood-neutral", MoodPresenter.cssClass(null));
        assertFalse(MoodPresenter.headline(null).isBlank());
        assertEquals("Bahagia", MoodPresenter.label(Mood.HAPPY));
    }

    @Test
    void dateFormatterUsesIndonesianNames() {
        LocalDate d = LocalDate.of(2026, 12, 8);
        assertEquals("Selasa, 8 Desember 2026", DateFormatter.full(d));
        assertTrue(DateFormatter.dayMonth(d).startsWith("8 "));
        assertTrue(DateFormatter.dayShort(d).contains("8"));
        assertTrue(DateFormatter.monthYear(d).endsWith("2026"));
        assertTrue(DateFormatter.dayMonthYear(d).endsWith("2026"));
        assertTrue(DateFormatter.dateTime(LocalDateTime.of(2026, 12, 8, 15, 4)).endsWith("15:04"));
    }

    @Test
    void weekRangeHandlesMonthAndYearBoundaries() {
        String sameMonth = DateFormatter.weekRange(LocalDate.of(2026, 12, 7));
        assertTrue(sameMonth.startsWith("7 – 13 "));
        String crossMonth = DateFormatter.weekRange(LocalDate.of(2026, 11, 30));
        assertTrue(crossMonth.startsWith("30 "));
        assertTrue(crossMonth.contains(" – 6 "));
        String crossYear = DateFormatter.weekRange(LocalDate.of(2026, 12, 28));
        assertTrue(crossYear.contains("2026"));
        assertTrue(crossYear.contains("2027"));
    }

    @Test
    void textUtilsExcerptAndWordCount() {
        assertEquals("", TextUtils.excerpt(null, 10));
        assertEquals("pendek saja", TextUtils.excerpt("  pendek \n saja ", 50));
        String cut = TextUtils.excerpt("satu dua tiga empat lima enam tujuh", 15);
        assertTrue(cut.endsWith("…"));
        assertTrue(cut.length() <= 16);
        assertFalse(cut.contains("tiga e")); // tidak memotong di tengah kata
        assertTrue(TextUtils.excerpt("x".repeat(100), 10).endsWith("…"));
        assertEquals(0, TextUtils.wordCount(null));
        assertEquals(0, TextUtils.wordCount("   "));
        assertEquals(3, TextUtils.wordCount(" satu  dua\ntiga "));
    }

    // ---------------- LocalFileStorage ----------------

    private static byte[] png() {
        byte[] b = new byte[32];
        b[0] = (byte) 0x89;
        b[1] = 'P';
        b[2] = 'N';
        b[3] = 'G';
        return b;
    }

    @Test
    void storageSavesValidImageUnderPublicPathAndDeletesIt() throws IOException {
        Path root = Files.createTempDirectory("uploads-test");
        LocalFileStorage storage = new LocalFileStorage(root, 1024 * 1024);
        String path = storage.storeImage(png(), "Foto Saya.PNG", "profile");
        assertTrue(path.startsWith("/uploads/profile/"));
        assertTrue(path.endsWith(".png"));
        Path onDisk = root.resolve(path.substring("/uploads/".length()));
        assertTrue(Files.exists(onDisk));

        storage.delete(path);
        assertFalse(Files.exists(onDisk));
        storage.delete(path); // sudah hilang: tidak error
    }

    @Test
    void storageRejectsBadFiles() throws IOException {
        LocalFileStorage storage = new LocalFileStorage(Files.createTempDirectory("uploads-test"), 100);
        assertThrows(ValidationException.class, () -> storage.storeImage(null, "a.png", "p"));
        assertThrows(ValidationException.class, () -> storage.storeImage(new byte[0], "a.png", "p"));
        assertThrows(ValidationException.class, () -> storage.storeImage(new byte[101], "a.png", "p"));
        assertThrows(ValidationException.class, () -> storage.storeImage(png(), "a.exe", "p"));
        assertThrows(ValidationException.class, () -> storage.storeImage(png(), null, "p"));
        assertThrows(ValidationException.class, () -> storage.storeImage(png(), "noext", "p"));
        // ekstensi benar tetapi isinya bukan gambar
        assertThrows(ValidationException.class, () -> storage.storeImage(new byte[32], "a.png", "p"));
        assertThrows(ValidationException.class, () -> storage.storeImage("<script>alert(1)</script>".getBytes(), "a.png", "p"));
    }

    @Test
    void storageAcceptsOtherImageSignaturesAndSanitizesSubDir() throws IOException {
        Path root = Files.createTempDirectory("uploads-test");
        LocalFileStorage storage = new LocalFileStorage(root, 1024);
        byte[] jpg = new byte[16];
        jpg[0] = (byte) 0xFF;
        jpg[1] = (byte) 0xD8;
        jpg[2] = (byte) 0xFF;
        assertTrue(storage.storeImage(jpg, "a.jpeg", "../../etc").endsWith(".jpg"));
        byte[] gif = new byte[16];
        gif[0] = 'G';
        gif[1] = 'I';
        gif[2] = 'F';
        gif[3] = '8';
        assertTrue(storage.storeImage(gif, "a.gif", "///").startsWith("/uploads/misc/"));
        byte[] webp = new byte[16];
        System.arraycopy("RIFF".getBytes(), 0, webp, 0, 4);
        System.arraycopy("WEBP".getBytes(), 0, webp, 8, 4);
        String p = storage.storeImage(webp, "a.webp", "avatar");
        assertTrue(Files.exists(root.resolve(p.substring("/uploads/".length()))));
        // sub-folder berbahaya tidak keluar dari root
        assertFalse(p.contains(".."));
    }

    @Test
    void storageDeleteIgnoresPathsOutsideUploadRoot() throws IOException {
        Path root = Files.createTempDirectory("uploads-test");
        Path outside = Files.createTempFile("outside", ".txt");
        LocalFileStorage storage = new LocalFileStorage(root, 1024);
        storage.delete(null);
        storage.delete("/etc/passwd");
        storage.delete("/uploads/../" + outside.getFileName());
        storage.delete("/uploads/../../../" + outside.toAbsolutePath().toString().substring(1));
        storage.delete("/uploads/a\0b"); // karakter yang tidak sah di semua sistem operasi
        assertTrue(Files.exists(outside));
        Files.deleteIfExists(outside);
    }

    // ---------------- in-memory repositories ----------------

    @Test
    void inMemoryRepositoryCopiesEntitiesLikeADatabaseWould() {
        InMemoryUserRepository repo = new InMemoryUserRepository();
        User u = repo.save(new User("rina", "h", "Rina", Role.USER, LocalDateTime.now()));
        assertNotNull(u.getId());
        u.setFullName("Diubah di luar repository");
        assertEquals("Rina", repo.findById(u.getId()).orElseThrow().getFullName());

        User loaded = repo.findById(u.getId()).orElseThrow();
        loaded.setFullName("Baru");
        repo.save(loaded);
        assertEquals("Baru", repo.findByUsername("rina").orElseThrow().getFullName());
        assertEquals(1, repo.count());
        assertEquals(1, repo.findAll().size());
        assertTrue(repo.findById(null).isEmpty());
        assertTrue(repo.findById(99).isEmpty());
        assertTrue(repo.findByUsername("tidakada").isEmpty());
        assertTrue(repo.deleteById(u.getId()));
        assertFalse(repo.deleteById(u.getId()));
    }

    @Test
    void inMemoryIdSequenceNeverReusesIds() {
        InMemoryUserRepository repo = new InMemoryUserRepository();
        User a = repo.save(new User("a", "h", "Aa", Role.USER, LocalDateTime.now()));
        repo.deleteById(a.getId());
        User b = repo.save(new User("b", "h", "Bb", Role.USER, LocalDateTime.now()));
        assertNotEquals(a.getId(), b.getId());
    }

    @Test
    void inMemoryJournalAndSummaryRepositoriesFilterByUser() {
        InMemoryJournalEntryRepository entries = new InMemoryJournalEntryRepository();
        JournalEntry e = new JournalEntry();
        e.setUserId(1);
        e.setTitle("t");
        e.setContent("c");
        e.setEntryDate(LocalDate.of(2026, 12, 8));
        e.setMood(Mood.CALM);
        entries.save(e);
        assertEquals(1, entries.countByUser(1));
        assertEquals(0, entries.countByUser(2));
        assertEquals(1, entries.moodDistribution(1, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)).get(Mood.CALM));
        assertEquals(1, entries.deleteByUserId(1));
        assertEquals(0, entries.deleteByUserId(1));

        InMemoryMoodSummaryRepository summaries = new InMemoryMoodSummaryRepository();
        MoodSummary old = summary(1, LocalDate.of(2026, 11, 30));
        MoodSummary recent = summary(1, LocalDate.of(2026, 12, 7));
        summaries.save(old);
        summaries.save(recent);
        assertEquals(LocalDate.of(2026, 12, 7), summaries.findLatestByUser(1).orElseThrow().getWeekStart());
        assertTrue(summaries.findLatestByUser(2).isEmpty());
        assertTrue(summaries.findByUserAndWeekStart(1, LocalDate.of(2026, 11, 30)).isPresent());
        assertEquals(2, summaries.deleteByUserId(1));
    }

    private static MoodSummary summary(int userId, LocalDate start) {
        MoodSummary s = new MoodSummary();
        s.setUserId(userId);
        s.setWeekStart(start);
        s.setWeekEnd(start.plusDays(6));
        s.setDominantMood(Mood.CALM);
        s.setEntryCount(1);
        s.setMoodCounts("CALM:1");
        s.setSummary("x");
        s.setSourceHash("h");
        return s;
    }
}

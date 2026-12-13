package org.delcom.ifs25016springbootjournal.adapter;

import org.delcom.ifs25016springbootjournal.adapter.repository.inmemory.InMemoryJournalEntryRepository;
import org.delcom.ifs25016springbootjournal.adapter.repository.inmemory.InMemoryMoodSummaryRepository;
import org.delcom.ifs25016springbootjournal.adapter.storage.LocalFileStorage;
import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.entity.MoodSummary;
import org.delcom.ifs25016springbootjournal.domain.exception.DomainException;
import org.delcom.ifs25016springbootjournal.domain.exception.ValidationException;
import org.delcom.ifs25016springbootjournal.domain.model.JournalQuery;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Kasus tepi penyimpanan file dan repository in-memory. */
class InfrastructureEdgeCaseTest {

    @TempDir
    Path dir;

    private static byte[] image(int[] positions, String values) {
        byte[] data = new byte[16];
        for (int i = 0; i < positions.length; i++) {
            data[positions[i]] = (byte) values.charAt(i);
        }
        return data;
    }

    @Test
    void storageRejectsEveryBrokenSignature() {
        LocalFileStorage storage = new LocalFileStorage(dir, 1024);
        int[][] positions = {{0, 1, 2, 3}, {0, 1, 2}, {0, 1, 2, 3}, {0, 1, 2, 3, 8, 9, 10, 11}};
        String[] signatures = {"\u0089PNG", "ÿØÿ", "GIF8", "RIFFWEBP"};
        for (int s = 0; s < signatures.length; s++) {
            byte[] valid = image(positions[s], signatures[s]);
            assertTrue(storage.storeImage(valid, "a.png", null).startsWith("/uploads/misc/"));
            for (int p : positions[s]) {
                byte[] broken = valid.clone();
                broken[p] = 1;
                assertThrows(ValidationException.class, () -> storage.storeImage(broken, "a.png", "x"));
            }
        }
        assertThrows(ValidationException.class, () -> storage.storeImage(new byte[4], "a.png", "x"));
    }

    @Test
    void storageReportsWriteFailureAndIgnoresDeleteFailure() throws IOException {
        Path file = Files.createFile(dir.resolve("bukan-folder"));
        LocalFileStorage broken = new LocalFileStorage(file, 1024);
        assertThrows(DomainException.class,
                () -> broken.storeImage(image(new int[]{0, 1, 2, 3}, "GIF8"), "a.gif", "x"));

        Path folder = Files.createDirectories(dir.resolve("berisi"));
        Files.createFile(folder.resolve("anak"));
        new LocalFileStorage(dir, 1024).delete("/uploads/berisi");
        assertTrue(Files.exists(folder));
    }

    @Test
    void inMemoryRepositoriesFilterByOwnerDateAndMood() {
        InMemoryJournalEntryRepository entries = new InMemoryJournalEntryRepository();
        LocalDate day = LocalDate.of(2026, 12, 8);
        JournalEntry e = new JournalEntry();
        e.setUserId(1);
        e.setTitle("Judul");
        e.setContent("isi khusus");
        e.setEntryDate(day);
        entries.save(e);

        assertEquals(0, entries.count(JournalQuery.forUser(1).withRange(null, day.minusDays(1))));
        assertEquals(1, entries.count(JournalQuery.forUser(1).withKeyword("khusus")));
        assertEquals(0, entries.count(JournalQuery.forUser(1).withKeyword("tidak ada")));
        assertTrue(entries.findEntryDates(2, day).isEmpty());
        assertTrue(entries.findEntryDates(1, day.plusDays(1)).isEmpty());
        assertTrue(entries.moodDistribution(1, day, day).isEmpty());
        e.setMood(Mood.CALM);
        entries.save(e);
        assertEquals(1L, entries.moodDistribution(1, day, day).get(Mood.CALM));

        InMemoryMoodSummaryRepository summaries = new InMemoryMoodSummaryRepository();
        MoodSummary s = new MoodSummary();
        s.setUserId(1);
        s.setWeekStart(day);
        summaries.save(s);
        assertEquals(0, summaries.deleteByUserId(2));
        assertEquals(1, summaries.deleteByUserId(1));
    }
}

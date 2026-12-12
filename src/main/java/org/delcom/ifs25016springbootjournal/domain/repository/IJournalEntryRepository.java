package org.delcom.ifs25016springbootjournal.domain.repository;

import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.model.JournalQuery;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface IJournalEntryRepository extends IRepository<JournalEntry, Integer> {

    LocalDate EARLIEST = LocalDate.of(1900, 1, 1);
    LocalDate LATEST = LocalDate.of(9999, 12, 31);

    /** Riwayat milik {@code q.userId()} dengan filter mood/tanggal/kata kunci, urut dan paginasi. */
    List<JournalEntry> search(JournalQuery q);

    /** Jumlah total hasil {@link #search} tanpa paginasi. */
    long count(JournalQuery q);

    /** Jurnal pada rentang tanggal (inklusif), urut naik berdasarkan tanggal lalu id. */
    List<JournalEntry> findByUserAndDateRange(int userId, LocalDate from, LocalDate to);

    long countByUser(int userId);

    /** Tanggal-tanggal unik yang punya jurnal sejak {@code from}, urut menurun. */
    List<LocalDate> findEntryDates(int userId, LocalDate from);

    /** Jumlah jurnal ter-analisis per mood pada rentang tanggal (inklusif). */
    Map<Mood, Long> moodDistribution(int userId, LocalDate from, LocalDate to);

    /** @return jumlah baris yang dihapus */
    int deleteByUserId(int userId);
}

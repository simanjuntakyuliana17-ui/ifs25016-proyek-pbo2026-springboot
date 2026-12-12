package org.delcom.ifs25016springbootjournal.domain.repository;

import org.delcom.ifs25016springbootjournal.domain.entity.MoodSummary;

import java.time.LocalDate;
import java.util.Optional;

public interface IMoodSummaryRepository extends IRepository<MoodSummary, Integer> {

    Optional<MoodSummary> findByUserAndWeekStart(int userId, LocalDate weekStart);

    Optional<MoodSummary> findLatestByUser(int userId);

    /** @return jumlah baris yang dihapus */
    int deleteByUserId(int userId);
}

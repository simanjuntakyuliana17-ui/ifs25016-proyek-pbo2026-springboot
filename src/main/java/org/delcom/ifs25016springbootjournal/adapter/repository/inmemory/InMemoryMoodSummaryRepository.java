package org.delcom.ifs25016springbootjournal.adapter.repository.inmemory;

import org.delcom.ifs25016springbootjournal.domain.entity.MoodSummary;
import org.delcom.ifs25016springbootjournal.domain.repository.IMoodSummaryRepository;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.Optional;

public class InMemoryMoodSummaryRepository extends InMemoryRepository<MoodSummary>
        implements IMoodSummaryRepository {

    public InMemoryMoodSummaryRepository() {
        super(MoodSummary::getId, MoodSummary::setId);
    }

    @Override
    protected MoodSummary copy(MoodSummary s) {
        MoodSummary c = new MoodSummary();
        c.setId(s.getId());
        c.setUserId(s.getUserId());
        c.setWeekStart(s.getWeekStart());
        c.setWeekEnd(s.getWeekEnd());
        c.setDominantMood(s.getDominantMood());
        c.setEntryCount(s.getEntryCount());
        c.setMoodCounts(s.getMoodCounts());
        c.setSummary(s.getSummary());
        c.setHighlights(s.getHighlights());
        c.setAdvice(s.getAdvice());
        c.setSourceHash(s.getSourceHash());
        c.setCreatedAt(s.getCreatedAt());
        return c;
    }

    @Override
    public Optional<MoodSummary> findByUserAndWeekStart(int userId, LocalDate weekStart) {
        return snapshot().stream()
                .filter(s -> s.getUserId() == userId && s.getWeekStart().equals(weekStart))
                .findFirst();
    }

    @Override
    public Optional<MoodSummary> findLatestByUser(int userId) {
        return snapshot().stream()
                .filter(s -> s.getUserId() == userId)
                .max(Comparator.comparing(MoodSummary::getWeekStart));
    }

    @Override
    public synchronized int deleteByUserId(int userId) {
        int before = store.size();
        store.values().removeIf(s -> s.getUserId() == userId);
        return before - store.size();
    }
}

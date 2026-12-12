package org.delcom.ifs25016springbootjournal.adapter.repository.inmemory;

import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.model.JournalQuery;
import org.delcom.ifs25016springbootjournal.domain.repository.IJournalEntryRepository;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

public class InMemoryJournalEntryRepository extends InMemoryRepository<JournalEntry>
        implements IJournalEntryRepository {

    public InMemoryJournalEntryRepository() {
        super(JournalEntry::getId, JournalEntry::setId);
    }

    @Override
    protected JournalEntry copy(JournalEntry s) {
        JournalEntry e = new JournalEntry();
        e.setId(s.getId());
        e.setUserId(s.getUserId());
        e.setTitle(s.getTitle());
        e.setContent(s.getContent());
        e.setEntryDate(s.getEntryDate());
        e.setMood(s.getMood());
        e.setMoodConfidence(s.getMoodConfidence());
        e.setMoodKeywords(s.getMoodKeywords());
        e.setMoodReason(s.getMoodReason());
        e.setReflection(s.getReflection());
        e.setReflectionQuestions(s.getReflectionQuestions());
        e.setReflectionStep(s.getReflectionStep());
        e.setContentHash(s.getContentHash());
        e.setAnalyzedAt(s.getAnalyzedAt());
        e.setReflectedAt(s.getReflectedAt());
        e.setCreatedAt(s.getCreatedAt());
        e.setUpdatedAt(s.getUpdatedAt());
        e.setMoodScore(s.getMoodScore());
        e.setCategory(s.getCategory());
        e.setTags(s.getTags());
        e.setTriggers(s.getTriggers());
        e.setAiTriggers(s.getAiTriggers());
        e.setReflectionAffirmation(s.getReflectionAffirmation());
        return e;
    }

    private List<JournalEntry> filtered(JournalQuery q) {
        String kw = q.keyword() == null ? null : q.keyword().toLowerCase(Locale.ROOT);
        return snapshot().stream()
                .filter(e -> e.getUserId() == q.userId())
                .filter(e -> q.mood() == null || e.getMood() == q.mood())
                .filter(e -> q.category() == null || e.getCategory() == q.category())
                .filter(e -> q.tag() == null || e.tagList().stream().anyMatch(t -> t.equalsIgnoreCase(q.tag())))
                .filter(e -> q.from() == null || !e.getEntryDate().isBefore(q.from()))
                .filter(e -> q.to() == null || !e.getEntryDate().isAfter(q.to()))
                .filter(e -> kw == null || e.getTitle().toLowerCase(Locale.ROOT).contains(kw)
                        || e.getContent().toLowerCase(Locale.ROOT).contains(kw))
                .collect(Collectors.toList());
    }

    @Override
    public List<JournalEntry> search(JournalQuery q) {
        Comparator<JournalEntry> cmp = Comparator.comparing(JournalEntry::getEntryDate)
                .thenComparing(JournalEntry::getId);
        if (q.newestFirst()) {
            cmp = cmp.reversed();
        }
        return filtered(q).stream().sorted(cmp).skip(q.offset()).limit(q.limit()).collect(Collectors.toList());
    }

    @Override
    public long count(JournalQuery q) {
        return filtered(q).size();
    }

    @Override
    public List<JournalEntry> findByUserAndDateRange(int userId, LocalDate from, LocalDate to) {
        return snapshot().stream()
                .filter(e -> e.getUserId() == userId)
                .filter(e -> !e.getEntryDate().isBefore(from) && !e.getEntryDate().isAfter(to))
                .sorted(Comparator.comparing(JournalEntry::getEntryDate).thenComparing(JournalEntry::getId))
                .collect(Collectors.toList());
    }

    @Override
    public long countByUser(int userId) {
        return snapshot().stream().filter(e -> e.getUserId() == userId).count();
    }

    @Override
    public List<LocalDate> findEntryDates(int userId, LocalDate from) {
        return snapshot().stream()
                .filter(e -> e.getUserId() == userId && !e.getEntryDate().isBefore(from))
                .map(JournalEntry::getEntryDate)
                .distinct()
                .sorted(Comparator.reverseOrder())
                .collect(Collectors.toList());
    }

    @Override
    public Map<Mood, Long> moodDistribution(int userId, LocalDate from, LocalDate to) {
        Map<Mood, Long> out = new EnumMap<>(Mood.class);
        for (JournalEntry e : findByUserAndDateRange(userId, from, to)) {
            if (e.getMood() != null) {
                out.merge(e.getMood(), 1L, Long::sum);
            }
        }
        return out;
    }

    @Override
    public synchronized int deleteByUserId(int userId) {
        int before = store.size();
        store.values().removeIf(e -> e.getUserId() == userId);
        return before - store.size();
    }
}

package org.delcom.ifs25016springbootjournal.domain;

import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.entity.MoodSummary;
import org.delcom.ifs25016springbootjournal.domain.entity.Role;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.domain.model.JournalQuery;
import org.delcom.ifs25016springbootjournal.domain.model.TextLists;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DomainTest {

    @Test
    void moodParseUnderstandsIndonesianAndEnglishAliases() {
        assertEquals(Mood.HAPPY, Mood.parse("happy").orElseThrow());
        assertEquals(Mood.HAPPY, Mood.parse(" Bahagia ").orElseThrow());
        assertEquals(Mood.ANXIOUS, Mood.parse("cemas").orElseThrow());
        assertEquals(Mood.SAD, Mood.parse("SEDIH").orElseThrow());
        assertEquals(Mood.ANGRY, Mood.parse("marah").orElseThrow());
        assertEquals(Mood.CALM, Mood.parse("tenang").orElseThrow());
        assertEquals(Mood.NEUTRAL, Mood.parse("netral").orElseThrow());
        assertTrue(Mood.parse("bingung banget").isEmpty());
        assertTrue(Mood.parse(null).isEmpty());
    }

    @Test
    void textListsRoundTripAndDropBlanks() {
        assertEquals("a\nb", TextLists.join(List.of("a", " ", "b")));
        assertNull(TextLists.join(List.of()));
        assertNull(TextLists.join(null));
        assertNull(TextLists.join(List.of(" ", "")));
        assertEquals(List.of("a", "b"), TextLists.split("a\n\n b \r\n"));
        assertTrue(TextLists.split(null).isEmpty());
        assertTrue(TextLists.split("  ").isEmpty());
        // baris baru di dalam item diratakan agar tidak memecah item
        assertEquals("satu dua", TextLists.join(List.of("satu\ndua")));
    }

    @Test
    void moodSummaryCountsEncodeAndDecode() {
        Map<Mood, Long> counts = new EnumMap<>(Mood.class);
        counts.put(Mood.HAPPY, 2L);
        counts.put(Mood.SAD, 1L);
        counts.put(Mood.CALM, 0L);
        String encoded = MoodSummary.encodeCounts(counts);
        assertEquals("HAPPY:2,SAD:1", encoded);
        assertEquals(counts.get(Mood.HAPPY), MoodSummary.decodeCounts(encoded).get(Mood.HAPPY));
        assertEquals(2, MoodSummary.decodeCounts(encoded).size());
        assertTrue(MoodSummary.decodeCounts(null).isEmpty());
        assertTrue(MoodSummary.decodeCounts("").isEmpty());
        // entri rusak diabaikan, yang benar tetap terbaca
        Map<Mood, Long> messy = MoodSummary.decodeCounts("HAPPY:x,SAD:3,ngawur,UNKNOWN:2,CALM");
        assertEquals(1, messy.size());
        assertEquals(3L, messy.get(Mood.SAD));
    }

    @Test
    void moodSummaryExposesHighlightsAndCounts() {
        MoodSummary s = new MoodSummary();
        s.setHighlights("satu\ndua");
        s.setMoodCounts("CALM:4");
        assertEquals(List.of("satu", "dua"), s.highlightList());
        assertEquals(4L, s.countsMap().get(Mood.CALM));
    }

    @Test
    void journalEntryClearAnalysisRemovesEverythingDerived() {
        JournalEntry e = new JournalEntry();
        e.setMood(Mood.SAD);
        e.setMoodConfidence(80);
        e.setMoodKeywords("a\nb");
        e.setMoodReason("r");
        e.setReflection("x");
        e.setReflectionQuestions("q1\nq2");
        e.setReflectionStep("s");
        e.setContentHash("h");
        e.setAnalyzedAt(LocalDateTime.now());
        e.setReflectedAt(LocalDateTime.now());
        assertTrue(e.isAnalyzed());
        assertTrue(e.hasReflection());
        assertEquals(List.of("a", "b"), e.keywordList());
        assertEquals(List.of("q1", "q2"), e.questionList());

        e.clearAnalysis();
        assertFalse(e.isAnalyzed());
        assertFalse(e.hasReflection());
        assertNull(e.getMoodConfidence());
        assertNull(e.getContentHash());
        assertNull(e.getAnalyzedAt());
        assertNull(e.getReflectedAt());
    }

    @Test
    void userHelpers() {
        User u = new User("rina", "h", "  Rina Putri Sari ", Role.ADMIN, LocalDateTime.now());
        assertTrue(u.isAdmin());
        assertEquals("Rina", u.firstName());
        u.setFullName(" ");
        assertEquals("rina", u.firstName());
        u.setRole(Role.USER);
        assertFalse(u.isAdmin());
    }

    @Test
    void journalQueryNormalizesAndCopies() {
        JournalQuery q = new JournalQuery(1, null, null, null, null, null, "  ", true, 0, -5);
        assertEquals(JournalQuery.DEFAULT_LIMIT, q.limit());
        assertEquals(0, q.offset());
        assertNull(q.keyword());

        LocalDate d = LocalDate.of(2026, 1, 1);
        JournalQuery r = JournalQuery.forUser(7).withMood(Mood.SAD).withRange(d, d.plusDays(3))
                .withKeyword("kerja").withNewestFirst(false).withPage(5, 10);
        assertEquals(7, r.userId());
        assertEquals(Mood.SAD, r.mood());
        assertEquals(d, r.from());
        assertEquals(d.plusDays(3), r.to());
        assertEquals("kerja", r.keyword());
        assertFalse(r.newestFirst());
        assertEquals(5, r.limit());
        assertEquals(10, r.offset());
    }
}

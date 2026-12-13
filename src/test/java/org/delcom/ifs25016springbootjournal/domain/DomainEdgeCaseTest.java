package org.delcom.ifs25016springbootjournal.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import org.delcom.ifs25016springbootjournal.TestSupport;
import org.delcom.ifs25016springbootjournal.domain.entity.ComfortItem;
import org.delcom.ifs25016springbootjournal.domain.entity.ComfortKind;
import org.delcom.ifs25016springbootjournal.domain.entity.JournalCategory;
import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.entity.MoodSummary;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.domain.model.Affirmations;
import org.delcom.ifs25016springbootjournal.domain.model.EntryMeta;
import org.delcom.ifs25016springbootjournal.domain.model.JournalQuery;
import org.delcom.ifs25016springbootjournal.domain.model.TextLists;
import org.delcom.ifs25016springbootjournal.domain.model.Triggers;
import org.junit.jupiter.api.Test;

/** Kasus tepi untuk entity dan value object. */
class DomainEdgeCaseTest {

    @Test
    void presetListsAndAffirmationsAreAvailable() {
        assertFalse(Triggers.PRESETS.isEmpty());
        for (int i = 0; i < 9; i++) {
            LocalDate day = TestSupport.TODAY.plusDays(i);
            assertFalse(Affirmations.forDay(day, null).isBlank());
            for (Mood m : Mood.values()) {
                assertFalse(Affirmations.forDay(day, m).isBlank());
            }
        }
    }

    @Test
    void blankAndUnknownTextIsNotParsed() {
        assertTrue(JournalCategory.parse(null).isEmpty());
        assertTrue(JournalCategory.parse("  ").isEmpty());
        assertTrue(JournalCategory.parse("tidak ada").isEmpty());
        assertEquals(JournalCategory.WORK, JournalCategory.parse("kerja").orElseThrow());
        assertTrue(ComfortKind.parse(null).isEmpty());
        assertTrue(ComfortKind.parse(" ").isEmpty());
        assertTrue(ComfortKind.parse("tidak ada").isEmpty());
        for (ComfortKind k : ComfortKind.values()) {
            assertFalse(k.label().isBlank());
            assertFalse(k.emoji().isBlank());
            assertEquals(k, ComfortKind.parse(k.name()).orElseThrow());
        }
    }

    @Test
    void defaultScoreCoversEveryMood() {
        Map<Mood, Integer> expected = Map.of(Mood.HAPPY, 5, Mood.CALM, 4, Mood.NEUTRAL, 3,
                Mood.ANXIOUS, 2, Mood.SAD, 2, Mood.ANGRY, 2);
        expected.forEach((mood, score) -> assertEquals(score, mood.defaultScore()));
    }

    @Test
    void valueObjectsNormalizeMissingData() {
        EntryMeta meta = new EntryMeta(null, null, null);
        assertTrue(meta.tags().isEmpty());
        assertTrue(meta.triggers().isEmpty());
        assertEquals("a", TextLists.join(Arrays.asList(null, " ", "a")));
        assertNull(JournalQuery.forUser(1).withTag("  ").tag());
        assertEquals("kerja", JournalQuery.forUser(1).withTag("kerja").tag());
    }

    @Test
    void entitiesHandleEmptyValues() {
        JournalEntry e = new JournalEntry();
        assertNull(e.scoreOrNull());
        assertFalse(e.hasReflection());
        e.setReflection("  ");
        assertFalse(e.hasReflection());
        e.setMood(Mood.CALM);
        assertEquals(4, e.scoreOrNull());
        e.setMoodScore(2);
        assertEquals(2, e.scoreOrNull());

        User u = new User();
        String whenMissing = u.firstName();
        u.setFullName("   ");
        assertEquals(whenMissing, u.firstName());
        u.setFullName("Rina Sari");
        assertEquals("Rina", u.firstName());

        ComfortItem item = new ComfortItem();
        assertTrue(item.fits(Mood.SAD));
        item.setForMood(Mood.SAD);
        assertTrue(item.fits(null));
        assertTrue(item.fits(Mood.SAD));
        assertFalse(item.fits(Mood.HAPPY));

        Map<Mood, Long> counts = new LinkedHashMap<>();
        counts.put(Mood.HAPPY, 2L);
        counts.put(Mood.SAD, 0L);
        counts.put(Mood.CALM, null);
        assertEquals("HAPPY:2", MoodSummary.encodeCounts(counts));
    }
}

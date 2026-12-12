package org.delcom.ifs25016springbootjournal.domain.model;

import org.delcom.ifs25016springbootjournal.domain.entity.JournalCategory;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;

import java.time.LocalDate;

/**
 * Kriteria pencarian riwayat jurnal. {@code userId} selalu wajib: itulah yang menjamin pengguna
 * hanya melihat jurnal miliknya.
 */
public record JournalQuery(int userId, Mood mood, JournalCategory category, String tag, LocalDate from, LocalDate to,
                           String keyword, boolean newestFirst, int limit, int offset) {

    public static final int DEFAULT_LIMIT = 10;

    public JournalQuery {
        if (limit <= 0) {
            limit = DEFAULT_LIMIT;
        }
        if (offset < 0) {
            offset = 0;
        }
        if (keyword != null && keyword.isBlank()) {
            keyword = null;
        }
        if (tag != null && tag.isBlank()) {
            tag = null;
        }
    }

    public static JournalQuery forUser(int userId) {
        return new JournalQuery(userId, null, null, null, null, null, null, true, DEFAULT_LIMIT, 0);
    }

    public JournalQuery withMood(Mood newMood) {
        return new JournalQuery(userId, newMood, category, tag, from, to, keyword, newestFirst, limit, offset);
    }

    public JournalQuery withCategory(JournalCategory newCategory) {
        return new JournalQuery(userId, mood, newCategory, tag, from, to, keyword, newestFirst, limit, offset);
    }

    public JournalQuery withTag(String newTag) {
        return new JournalQuery(userId, mood, category, newTag, from, to, keyword, newestFirst, limit, offset);
    }

    public JournalQuery withRange(LocalDate newFrom, LocalDate newTo) {
        return new JournalQuery(userId, mood, category, tag, newFrom, newTo, keyword, newestFirst, limit, offset);
    }

    public JournalQuery withKeyword(String newKeyword) {
        return new JournalQuery(userId, mood, category, tag, from, to, newKeyword, newestFirst, limit, offset);
    }

    public JournalQuery withNewestFirst(boolean newest) {
        return new JournalQuery(userId, mood, category, tag, from, to, keyword, newest, limit, offset);
    }

    public JournalQuery withPage(int newLimit, int newOffset) {
        return new JournalQuery(userId, mood, category, tag, from, to, keyword, newestFirst, newLimit, newOffset);
    }
}

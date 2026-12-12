package org.delcom.ifs25016springbootjournal.adapter.repository.jdbc;

import org.delcom.ifs25016springbootjournal.domain.entity.JournalCategory;
import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.model.JournalQuery;
import org.delcom.ifs25016springbootjournal.domain.repository.IJournalEntryRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class JdbcJournalEntryRepository extends AbstractJdbcRepository<JournalEntry>
        implements IJournalEntryRepository {

    private static final List<String> COLUMNS = List.of(
            "user_id", "title", "content", "entry_date", "mood", "mood_confidence", "mood_keywords",
            "mood_reason", "reflection", "reflection_questions", "reflection_step", "content_hash",
            "analyzed_at", "reflected_at", "created_at", "updated_at",
            "mood_score", "category", "tags", "triggers", "ai_triggers", "reflection_affirmation");

    public JdbcJournalEntryRepository(DataSource dataSource) {
        super(dataSource);
    }

    @Override
    protected String table() {
        return "journal_entries";
    }

    @Override
    protected List<String> columns() {
        return COLUMNS;
    }

    @Override
    protected JournalEntry map(ResultSet rs) throws SQLException {
        JournalEntry e = new JournalEntry();
        e.setId(rs.getInt("id"));
        e.setUserId(rs.getInt("user_id"));
        e.setTitle(rs.getString("title"));
        e.setContent(rs.getString("content"));
        e.setEntryDate(getDate(rs, "entry_date"));
        String mood = rs.getString("mood");
        e.setMood(mood == null ? null : Mood.parse(mood).orElse(null));
        e.setMoodConfidence(getInteger(rs, "mood_confidence"));
        e.setMoodKeywords(rs.getString("mood_keywords"));
        e.setMoodReason(rs.getString("mood_reason"));
        e.setReflection(rs.getString("reflection"));
        e.setReflectionQuestions(rs.getString("reflection_questions"));
        e.setReflectionStep(rs.getString("reflection_step"));
        e.setContentHash(rs.getString("content_hash"));
        e.setAnalyzedAt(getTimestamp(rs, "analyzed_at"));
        e.setReflectedAt(getTimestamp(rs, "reflected_at"));
        e.setCreatedAt(getTimestamp(rs, "created_at"));
        e.setUpdatedAt(getTimestamp(rs, "updated_at"));
        e.setMoodScore(getInteger(rs, "mood_score"));
        e.setCategory(JournalCategory.parse(rs.getString("category")).orElse(null));
        e.setTags(rs.getString("tags"));
        e.setTriggers(rs.getString("triggers"));
        e.setAiTriggers(rs.getString("ai_triggers"));
        e.setReflectionAffirmation(rs.getString("reflection_affirmation"));
        return e;
    }

    @Override
    protected void bind(PreparedStatement ps, JournalEntry e) throws SQLException {
        ps.setInt(1, e.getUserId());
        ps.setString(2, e.getTitle());
        ps.setString(3, e.getContent());
        setDate(ps, 4, e.getEntryDate());
        setString(ps, 5, e.getMood() == null ? null : e.getMood().name());
        setInt(ps, 6, e.getMoodConfidence());
        setString(ps, 7, e.getMoodKeywords());
        setString(ps, 8, e.getMoodReason());
        setString(ps, 9, e.getReflection());
        setString(ps, 10, e.getReflectionQuestions());
        setString(ps, 11, e.getReflectionStep());
        setString(ps, 12, e.getContentHash());
        setTimestamp(ps, 13, e.getAnalyzedAt());
        setTimestamp(ps, 14, e.getReflectedAt());
        setTimestamp(ps, 15, e.getCreatedAt());
        setTimestamp(ps, 16, e.getUpdatedAt());
        setInt(ps, 17, e.getMoodScore());
        setString(ps, 18, e.getCategory() == null ? null : e.getCategory().name());
        setString(ps, 19, e.getTags());
        setString(ps, 20, e.getTriggers());
        setString(ps, 21, e.getAiTriggers());
        setString(ps, 22, e.getReflectionAffirmation());
    }

    @Override
    protected Integer idOf(JournalEntry e) {
        return e.getId();
    }

    @Override
    protected void assignId(JournalEntry e, Integer id) {
        e.setId(id);
    }

    // ---------- query khusus ----------

    /** WHERE bersama untuk search dan count; semua nilai lewat parameter (tanpa konkatenasi input). */
    private record Where(String sql, List<Object> params) {
    }

    private static Where where(JournalQuery q) {
        StringBuilder sb = new StringBuilder(" WHERE user_id = ?");
        List<Object> params = new ArrayList<>();
        params.add(q.userId());
        if (q.mood() != null) {
            sb.append(" AND mood = ?");
            params.add(q.mood().name());
        }
        if (q.category() != null) {
            sb.append(" AND category = ?");
            params.add(q.category().name());
        }
        if (q.tag() != null) {
            // Tag disimpan satu per baris; cocokkan sebagai baris utuh agar "kerja" tidak cocok dengan "kerjaan".
            sb.append(" AND (LOWER(tags) = ? OR LOWER(tags) LIKE ? ESCAPE '!' OR LOWER(tags) LIKE ? ESCAPE '!'"
                    + " OR LOWER(tags) LIKE ? ESCAPE '!')");
            String t = q.tag().toLowerCase(java.util.Locale.ROOT);
            String esc = escapeLike(t);
            params.add(t);
            params.add(esc + "\n%");
            params.add("%\n" + esc);
            params.add("%\n" + esc + "\n%");
        }
        if (q.from() != null) {
            sb.append(" AND entry_date >= ?");
            params.add(Date.valueOf(q.from()));
        }
        if (q.to() != null) {
            sb.append(" AND entry_date <= ?");
            params.add(Date.valueOf(q.to()));
        }
        if (q.keyword() != null) {
            sb.append(" AND (LOWER(title) LIKE ? ESCAPE '!' OR LOWER(content) LIKE ? ESCAPE '!')");
            String like = "%" + escapeLike(q.keyword().toLowerCase(java.util.Locale.ROOT)) + "%";
            params.add(like);
            params.add(like);
        }
        return new Where(sb.toString(), params);
    }

    /** Meng-escape karakter khusus LIKE agar kata kunci diperlakukan sebagai teks biasa. */
    static String escapeLike(String s) {
        return s.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    private static void bindAll(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            ps.setObject(i + 1, params.get(i));
        }
    }

    @Override
    public List<JournalEntry> search(JournalQuery q) {
        Where w = where(q);
        String dir = q.newestFirst() ? "DESC" : "ASC";
        String sql = "SELECT * FROM journal_entries" + w.sql()
                + " ORDER BY entry_date " + dir + ", id " + dir + " LIMIT ? OFFSET ?";
        return query(sql, ps -> {
            bindAll(ps, w.params());
            ps.setInt(w.params().size() + 1, q.limit());
            ps.setInt(w.params().size() + 2, q.offset());
        });
    }

    @Override
    public long count(JournalQuery q) {
        Where w = where(q);
        return scalarLong("SELECT COUNT(*) FROM journal_entries" + w.sql(), ps -> bindAll(ps, w.params()));
    }

    @Override
    public List<JournalEntry> findByUserAndDateRange(int userId, LocalDate from, LocalDate to) {
        return query("SELECT * FROM journal_entries WHERE user_id = ? AND entry_date >= ? AND entry_date <= ? "
                + "ORDER BY entry_date ASC, id ASC", ps -> {
            ps.setInt(1, userId);
            ps.setDate(2, Date.valueOf(from));
            ps.setDate(3, Date.valueOf(to));
        });
    }

    @Override
    public long countByUser(int userId) {
        return scalarLong("SELECT COUNT(*) FROM journal_entries WHERE user_id = ?", ps -> ps.setInt(1, userId));
    }

    @Override
    public List<LocalDate> findEntryDates(int userId, LocalDate from) {
        String sql = "SELECT DISTINCT entry_date FROM journal_entries WHERE user_id = ? AND entry_date >= ? "
                + "ORDER BY entry_date DESC";
        try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setDate(2, Date.valueOf(from));
            try (ResultSet rs = ps.executeQuery()) {
                List<LocalDate> out = new ArrayList<>();
                while (rs.next()) {
                    out.add(rs.getDate(1).toLocalDate());
                }
                return out;
            }
        } catch (SQLException e) {
            throw wrap("membaca tanggal jurnal", e);
        }
    }

    @Override
    public Map<Mood, Long> moodDistribution(int userId, LocalDate from, LocalDate to) {
        String sql = "SELECT mood, COUNT(*) FROM journal_entries WHERE user_id = ? AND mood IS NOT NULL "
                + "AND entry_date >= ? AND entry_date <= ? GROUP BY mood";
        try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setDate(2, Date.valueOf(from));
            ps.setDate(3, Date.valueOf(to));
            try (ResultSet rs = ps.executeQuery()) {
                Map<Mood, Long> out = new EnumMap<>(Mood.class);
                while (rs.next()) {
                    Mood.parse(rs.getString(1)).ifPresent(m -> {
                        try {
                            out.put(m, rs.getLong(2));
                        } catch (SQLException e) {
                            throw wrap("membaca statistik mood", e);
                        }
                    });
                }
                return out;
            }
        } catch (SQLException e) {
            throw wrap("membaca statistik mood", e);
        }
    }

    @Override
    public int deleteByUserId(int userId) {
        return execute("DELETE FROM journal_entries WHERE user_id = ?", ps -> ps.setInt(1, userId));
    }
}

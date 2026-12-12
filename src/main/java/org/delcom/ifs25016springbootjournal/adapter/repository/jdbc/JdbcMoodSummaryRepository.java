package org.delcom.ifs25016springbootjournal.adapter.repository.jdbc;

import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.entity.MoodSummary;
import org.delcom.ifs25016springbootjournal.domain.repository.IMoodSummaryRepository;

import javax.sql.DataSource;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public class JdbcMoodSummaryRepository extends AbstractJdbcRepository<MoodSummary>
        implements IMoodSummaryRepository {

    private static final List<String> COLUMNS = List.of(
            "user_id", "week_start", "week_end", "dominant_mood", "entry_count", "mood_counts",
            "summary", "highlights", "advice", "source_hash", "created_at");

    public JdbcMoodSummaryRepository(DataSource dataSource) {
        super(dataSource);
    }

    @Override
    protected String table() {
        return "mood_summaries";
    }

    @Override
    protected List<String> columns() {
        return COLUMNS;
    }

    @Override
    protected MoodSummary map(ResultSet rs) throws SQLException {
        MoodSummary s = new MoodSummary();
        s.setId(rs.getInt("id"));
        s.setUserId(rs.getInt("user_id"));
        s.setWeekStart(getDate(rs, "week_start"));
        s.setWeekEnd(getDate(rs, "week_end"));
        s.setDominantMood(Mood.parse(rs.getString("dominant_mood")).orElse(Mood.NEUTRAL));
        s.setEntryCount(rs.getInt("entry_count"));
        s.setMoodCounts(rs.getString("mood_counts"));
        s.setSummary(rs.getString("summary"));
        s.setHighlights(rs.getString("highlights"));
        s.setAdvice(rs.getString("advice"));
        s.setSourceHash(rs.getString("source_hash"));
        s.setCreatedAt(getTimestamp(rs, "created_at"));
        return s;
    }

    @Override
    protected void bind(PreparedStatement ps, MoodSummary s) throws SQLException {
        ps.setInt(1, s.getUserId());
        setDate(ps, 2, s.getWeekStart());
        setDate(ps, 3, s.getWeekEnd());
        ps.setString(4, s.getDominantMood().name());
        ps.setInt(5, s.getEntryCount());
        ps.setString(6, s.getMoodCounts());
        ps.setString(7, s.getSummary());
        setString(ps, 8, s.getHighlights());
        setString(ps, 9, s.getAdvice());
        ps.setString(10, s.getSourceHash());
        setTimestamp(ps, 11, s.getCreatedAt());
    }

    @Override
    protected Integer idOf(MoodSummary s) {
        return s.getId();
    }

    @Override
    protected void assignId(MoodSummary s, Integer id) {
        s.setId(id);
    }

    @Override
    public Optional<MoodSummary> findByUserAndWeekStart(int userId, LocalDate weekStart) {
        return queryOne("SELECT * FROM mood_summaries WHERE user_id = ? AND week_start = ?", ps -> {
            ps.setInt(1, userId);
            ps.setDate(2, Date.valueOf(weekStart));
        });
    }

    @Override
    public Optional<MoodSummary> findLatestByUser(int userId) {
        return queryOne("SELECT * FROM mood_summaries WHERE user_id = ? ORDER BY week_start DESC LIMIT 1",
                ps -> ps.setInt(1, userId));
    }

    @Override
    public int deleteByUserId(int userId) {
        return execute("DELETE FROM mood_summaries WHERE user_id = ?", ps -> ps.setInt(1, userId));
    }
}

package org.delcom.ifs25016springbootjournal.adapter.repository.jdbc;

import org.delcom.ifs25016springbootjournal.domain.entity.ComfortItem;
import org.delcom.ifs25016springbootjournal.domain.entity.ComfortKind;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.repository.IComfortItemRepository;

import javax.sql.DataSource;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public class JdbcComfortItemRepository extends AbstractJdbcRepository<ComfortItem> implements IComfortItemRepository {

    private static final List<String> COLUMNS =
            List.of("user_id", "kind", "title", "content", "for_mood", "created_at");

    public JdbcComfortItemRepository(DataSource dataSource) {
        super(dataSource);
    }

    @Override
    protected String table() {
        return "comfort_items";
    }

    @Override
    protected List<String> columns() {
        return COLUMNS;
    }

    @Override
    protected ComfortItem map(ResultSet rs) throws SQLException {
        ComfortItem c = new ComfortItem();
        c.setId(rs.getInt("id"));
        c.setUserId(rs.getInt("user_id"));
        c.setKind(ComfortKind.parse(rs.getString("kind")).orElse(ComfortKind.OTHER));
        c.setTitle(rs.getString("title"));
        c.setContent(rs.getString("content"));
        String mood = rs.getString("for_mood");
        c.setForMood(mood == null ? null : Mood.parse(mood).orElse(null));
        c.setCreatedAt(getTimestamp(rs, "created_at"));
        return c;
    }

    @Override
    protected void bind(PreparedStatement ps, ComfortItem c) throws SQLException {
        ps.setInt(1, c.getUserId());
        ps.setString(2, c.getKind().name());
        ps.setString(3, c.getTitle());
        setString(ps, 4, c.getContent());
        setString(ps, 5, c.getForMood() == null ? null : c.getForMood().name());
        setTimestamp(ps, 6, c.getCreatedAt());
    }

    @Override
    protected Integer idOf(ComfortItem c) {
        return c.getId();
    }

    @Override
    protected void assignId(ComfortItem c, Integer id) {
        c.setId(id);
    }

    @Override
    public List<ComfortItem> findByUser(int userId) {
        return query("SELECT * FROM comfort_items WHERE user_id = ? ORDER BY created_at DESC, id DESC",
                ps -> ps.setInt(1, userId));
    }

    @Override
    public int deleteByUserId(int userId) {
        return execute("DELETE FROM comfort_items WHERE user_id = ?", ps -> ps.setInt(1, userId));
    }
}

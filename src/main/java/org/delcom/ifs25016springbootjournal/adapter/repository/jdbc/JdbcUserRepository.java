package org.delcom.ifs25016springbootjournal.adapter.repository.jdbc;

import org.delcom.ifs25016springbootjournal.domain.entity.Role;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.domain.repository.IUserRepository;

import javax.sql.DataSource;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

public class JdbcUserRepository extends AbstractJdbcRepository<User> implements IUserRepository {

    private static final List<String> COLUMNS =
            List.of("username", "password_hash", "full_name", "role", "photo_path", "created_at",
                    "reminder_enabled", "reminder_time");

    public JdbcUserRepository(DataSource dataSource) {
        super(dataSource);
    }

    @Override
    protected String table() {
        return "users";
    }

    @Override
    protected List<String> columns() {
        return COLUMNS;
    }

    @Override
    protected User map(ResultSet rs) throws SQLException {
        User u = new User();
        u.setId(rs.getInt("id"));
        u.setUsername(rs.getString("username"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setFullName(rs.getString("full_name"));
        u.setRole(Role.valueOf(rs.getString("role")));
        u.setPhotoPath(rs.getString("photo_path"));
        u.setCreatedAt(getTimestamp(rs, "created_at"));
        u.setReminderEnabled(rs.getBoolean("reminder_enabled"));
        String time = rs.getString("reminder_time");
        u.setReminderTime(time == null ? LocalTime.of(20, 0) : LocalTime.parse(time.substring(0, 5)));
        return u;
    }

    @Override
    protected void bind(PreparedStatement ps, User u) throws SQLException {
        ps.setString(1, u.getUsername());
        ps.setString(2, u.getPasswordHash());
        ps.setString(3, u.getFullName());
        ps.setString(4, u.getRole().name());
        setString(ps, 5, u.getPhotoPath());
        setTimestamp(ps, 6, u.getCreatedAt());
        ps.setBoolean(7, u.isReminderEnabled());
        setString(ps, 8, u.getReminderTime() == null ? null : u.getReminderTime().toString().substring(0, 5));
    }

    @Override
    protected Integer idOf(User u) {
        return u.getId();
    }

    @Override
    protected void assignId(User u, Integer id) {
        u.setId(id);
    }

    @Override
    public Optional<User> findByUsername(String username) {
        return queryOne("SELECT * FROM users WHERE username = ?", ps -> ps.setString(1, username));
    }
}

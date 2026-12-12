package org.delcom.ifs25016springbootjournal.adapter.repository.jdbc;

import org.delcom.ifs25016springbootjournal.domain.exception.PersistenceException;
import org.delcom.ifs25016springbootjournal.domain.repository.IRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Basis repository JDBC generik. Subclass hanya mendefinisikan nama tabel, pemetaan baris
 * ke entity, dan pengikatan parameter; operasi dasar (CRUD, count) ditangani di sini.
 * Semua {@link SQLException} dibungkus menjadi {@link PersistenceException}.
 */
public abstract class AbstractJdbcRepository<T> implements IRepository<T, Integer> {

    protected final DataSource dataSource;

    protected AbstractJdbcRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    protected abstract String table();

    /** Daftar kolom selain id, urutannya sama dengan {@link #bind}. */
    protected abstract List<String> columns();

    protected abstract T map(ResultSet rs) throws SQLException;

    /** Mengikat nilai kolom (urutan {@link #columns()}) mulai dari indeks 1. */
    protected abstract void bind(PreparedStatement ps, T entity) throws SQLException;

    protected abstract Integer idOf(T entity);

    protected abstract void assignId(T entity, Integer id);

    @Override
    public Optional<T> findById(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        return queryOne("SELECT * FROM " + table() + " WHERE id = ?", ps -> ps.setInt(1, id));
    }

    @Override
    public List<T> findAll() {
        return query("SELECT * FROM " + table() + " ORDER BY id", ps -> { });
    }

    @Override
    public T save(T entity) {
        return idOf(entity) == null ? insert(entity) : update(entity);
    }

    @Override
    public boolean deleteById(Integer id) {
        return execute("DELETE FROM " + table() + " WHERE id = ?", ps -> ps.setInt(1, id)) > 0;
    }

    @Override
    public long count() {
        return scalarLong("SELECT COUNT(*) FROM " + table(), ps -> { });
    }

    private T insert(T entity) {
        List<String> cols = columns();
        String sql = "INSERT INTO " + table() + " (" + String.join(", ", cols) + ") VALUES ("
                + "?, ".repeat(cols.size() - 1) + "?)";
        try (Connection c = dataSource.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, entity);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    assignId(entity, keys.getInt(1));
                }
            }
            return entity;
        } catch (SQLException e) {
            throw wrap("menyimpan data", e);
        }
    }

    private T update(T entity) {
        List<String> cols = columns();
        StringBuilder set = new StringBuilder();
        for (int i = 0; i < cols.size(); i++) {
            set.append(i == 0 ? "" : ", ").append(cols.get(i)).append(" = ?");
        }
        String sql = "UPDATE " + table() + " SET " + set + " WHERE id = ?";
        try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, entity);
            ps.setInt(cols.size() + 1, idOf(entity));
            ps.executeUpdate();
            return entity;
        } catch (SQLException e) {
            throw wrap("memperbarui data", e);
        }
    }

    // ---------- helper untuk subclass ----------

    @FunctionalInterface
    protected interface Binder {
        void accept(PreparedStatement ps) throws SQLException;
    }

    protected List<T> query(String sql, Binder binder) {
        try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            binder.accept(ps);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> out = new ArrayList<>();
                while (rs.next()) {
                    out.add(map(rs));
                }
                return out;
            }
        } catch (SQLException e) {
            throw wrap("membaca data", e);
        }
    }

    protected Optional<T> queryOne(String sql, Binder binder) {
        List<T> rows = query(sql, binder);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    protected int execute(String sql, Binder binder) {
        try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            binder.accept(ps);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw wrap("mengubah data", e);
        }
    }

    protected long scalarLong(String sql, Binder binder) {
        try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            binder.accept(ps);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        } catch (SQLException e) {
            throw wrap("menghitung data", e);
        }
    }

    protected static PersistenceException wrap(String action, SQLException e) {
        return new PersistenceException("Gagal " + action + ". Coba lagi sebentar lagi.", e);
    }

    // ---------- konversi tipe ----------

    protected static void setString(PreparedStatement ps, int idx, String v) throws SQLException {
        if (v == null) {
            ps.setNull(idx, Types.VARCHAR);
        } else {
            ps.setString(idx, v);
        }
    }

    protected static void setInt(PreparedStatement ps, int idx, Integer v) throws SQLException {
        if (v == null) {
            ps.setNull(idx, Types.INTEGER);
        } else {
            ps.setInt(idx, v);
        }
    }

    protected static void setDate(PreparedStatement ps, int idx, LocalDate v) throws SQLException {
        if (v == null) {
            ps.setNull(idx, Types.DATE);
        } else {
            ps.setDate(idx, Date.valueOf(v));
        }
    }

    protected static void setTimestamp(PreparedStatement ps, int idx, LocalDateTime v) throws SQLException {
        if (v == null) {
            ps.setNull(idx, Types.TIMESTAMP);
        } else {
            ps.setTimestamp(idx, Timestamp.valueOf(v));
        }
    }

    protected static LocalDate getDate(ResultSet rs, String col) throws SQLException {
        Date d = rs.getDate(col);
        return d == null ? null : d.toLocalDate();
    }

    protected static LocalDateTime getTimestamp(ResultSet rs, String col) throws SQLException {
        Timestamp t = rs.getTimestamp(col);
        return t == null ? null : t.toLocalDateTime();
    }

    protected static Integer getInteger(ResultSet rs, String col) throws SQLException {
        int v = rs.getInt(col);
        return rs.wasNull() ? null : v;
    }
}

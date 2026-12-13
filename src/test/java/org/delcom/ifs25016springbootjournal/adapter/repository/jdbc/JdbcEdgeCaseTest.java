package org.delcom.ifs25016springbootjournal.adapter.repository.jdbc;

import org.delcom.ifs25016springbootjournal.domain.entity.Role;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.domain.exception.PersistenceException;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Kegagalan database dan data kosong pada repository JDBC. */
class JdbcEdgeCaseTest {

    /** Objek JDBC tiruan: semua hasil kosong (false, 0, null). */
    private static <T> T empty(Class<T> type) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
            Class<?> result = method.getReturnType();
            if (result == Connection.class) {
                return empty(Connection.class);
            }
            if (result == PreparedStatement.class) {
                return empty(PreparedStatement.class);
            }
            if (result == ResultSet.class) {
                return empty(ResultSet.class);
            }
            if (result == boolean.class) {
                return false;
            }
            if (result == int.class) {
                return 0;
            }
            return null;
        }));
    }

    private static DataSource broken() {
        return (DataSource) Proxy.newProxyInstance(DataSource.class.getClassLoader(), new Class<?>[]{DataSource.class},
                (proxy, method, args) -> {
                    throw new SQLException("database mati");
                });
    }

    private static User newUser() {
        return new User("rina", "hash", "Rina", Role.USER, LocalDateTime.of(2026, 12, 8, 10, 0));
    }

    @Test
    void everyDatabaseFailureBecomesPersistenceException() {
        JdbcUserRepository users = new JdbcUserRepository(broken());
        JdbcJournalEntryRepository entries = new JdbcJournalEntryRepository(broken());
        User existing = newUser();
        existing.setId(1);
        LocalDate day = LocalDate.of(2026, 12, 8);
        assertThrows(PersistenceException.class, () -> users.save(existing));
        assertThrows(PersistenceException.class, () -> users.deleteById(1));
        assertThrows(PersistenceException.class, () -> entries.findEntryDates(1, day));
        assertThrows(PersistenceException.class, () -> entries.moodDistribution(1, day, day));
    }

    @Test
    void emptyResultsAreHandled() throws SQLException {
        JdbcUserRepository users = new JdbcUserRepository(empty(DataSource.class));
        assertNull(users.save(newUser()).getId());
        assertEquals(0, users.count());
        assertEquals(true, users.findById(null).isEmpty());

        PreparedStatement ps = empty(PreparedStatement.class);
        AbstractJdbcRepository.setDate(ps, 1, null);
        AbstractJdbcRepository.setDate(ps, 1, LocalDate.of(2026, 12, 8));
        assertNull(AbstractJdbcRepository.getDate(empty(ResultSet.class), "tanggal"));
    }

    @Test
    void missingReminderTimeFallsBackToEightPm() throws SQLException {
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        new SchemaInitializer(ds).initialize();
        try (Connection c = ds.getConnection(); Statement st = c.createStatement()) {
            st.execute("ALTER TABLE users ALTER COLUMN reminder_time DROP NOT NULL");
        }
        JdbcUserRepository users = new JdbcUserRepository(ds);
        User u = newUser();
        u.setReminderTime(null);
        users.save(u);
        assertEquals(LocalTime.of(20, 0), users.findById(u.getId()).orElseThrow().getReminderTime());
    }

    @Test
    void schemaFileProblemsAreReported() {
        assertThrows(IllegalStateException.class, () -> SchemaInitializer.readSchema("/tidak/ada.sql"));
        InputStream failing = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("rusak");
            }
        };
        assertThrows(IllegalStateException.class, () -> SchemaInitializer.readAll(failing, "schema.sql"));
    }
}

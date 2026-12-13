package org.delcom.ifs25016springbootjournal.adapter.repository.jdbc;

import org.delcom.ifs25016springbootjournal.domain.exception.PersistenceException;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** Membuat tabel dari {@code db/schema.sql} saat aplikasi start. Idempoten (CREATE ... IF NOT EXISTS). */
public class SchemaInitializer {

    private static final String RESOURCE = "/db/schema.sql";

    private final DataSource dataSource;

    public SchemaInitializer(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public void initialize() {
        List<String> statements = statements(readSchema(RESOURCE));
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement()) {
            for (String sql : statements) {
                st.execute(sql);
            }
        } catch (SQLException e) {
            throw new PersistenceException("Gagal membuat skema database. Periksa koneksi dan hak akses PostgreSQL.", e);
        }
    }

    static String readSchema(String resource) {
        return readAll(SchemaInitializer.class.getResourceAsStream(resource), resource);
    }

    static String readAll(InputStream source, String resource) {
        try (InputStream in = source) {
            if (in == null) {
                throw new IllegalStateException("Berkas " + resource + " tidak ditemukan di classpath.");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Gagal membaca " + resource, e);
        }
    }

    /** Membuang komentar "--" lalu memecah per ';'. */
    static List<String> statements(String script) {
        StringBuilder clean = new StringBuilder();
        for (String line : script.split("\\R")) {
            String t = line.strip();
            if (!t.startsWith("--")) {
                clean.append(line).append('\n');
            }
        }
        List<String> out = new ArrayList<>();
        for (String part : clean.toString().split(";")) {
            String sql = part.strip();
            if (!sql.isEmpty()) {
                out.add(sql);
            }
        }
        return out;
    }
}

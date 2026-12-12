package org.delcom.ifs25016springbootjournal;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Pembaca berkas {@code .env} sederhana. Nilai dari berkas hanya dipakai bila variabel itu belum
 * ada di environment OS maupun system property, sehingga konfigurasi server (Delcom, Docker)
 * selalu menang atas berkas lokal.
 */
public final class DotEnv {

    private DotEnv() {
    }

    /** Memuat {@code file} ke system property. Berkas yang tidak ada diabaikan. */
    public static int loadIntoSystemProperties(Path file) {
        return load(file, DotEnv::existing, System::setProperty);
    }

    static int load(Path file, Function<String, String> existing, BiConsumer<String, String> setter) {
        if (file == null || !Files.isRegularFile(file)) {
            return 0;
        }
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return 0;
        }
        int applied = 0;
        for (Map.Entry<String, String> e : parse(lines).entrySet()) {
            if (existing.apply(e.getKey()) == null) {
                setter.accept(e.getKey(), e.getValue());
                applied++;
            }
        }
        return applied;
    }

    private static String existing(String key) {
        String env = System.getenv(key);
        return env != null ? env : System.getProperty(key);
    }

    /** Mengurai baris {@code KEY=VALUE}. Komentar (#), baris kosong, dan baris tanpa '=' dilewati. */
    static Map<String, String> parse(List<String> lines) {
        Map<String, String> out = new LinkedHashMap<>();
        for (String raw : lines) {
            String line = raw.strip();
            if (line.startsWith("﻿")) {
                line = line.substring(1).strip();
            }
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            if (line.startsWith("export ")) {
                line = line.substring(7).strip();
            }
            int eq = line.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String key = line.substring(0, eq).strip();
            if (!key.matches("[A-Za-z_][A-Za-z0-9_.]*")) {
                continue;
            }
            out.put(key, unquote(line.substring(eq + 1).strip()));
        }
        return out;
    }

    private static String unquote(String value) {
        if (value.length() >= 2) {
            char first = value.charAt(0);
            char last = value.charAt(value.length() - 1);
            if ((first == '"' || first == '\'') && first == last) {
                return value.substring(1, value.length() - 1);
            }
        }
        int hash = value.indexOf(" #");
        return (hash >= 0 ? value.substring(0, hash) : value).strip();
    }
}

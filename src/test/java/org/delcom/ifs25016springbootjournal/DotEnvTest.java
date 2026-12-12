package org.delcom.ifs25016springbootjournal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class DotEnvTest {

    @Test
    void parseHandlesCommentsQuotesExportAndInlineComments() {
        Map<String, String> m = DotEnv.parse(List.of(
                "﻿# komentar", "", "A=1", "export B = dua ", "C=\"tiga # bukan komentar\"",
                "D='empat'", "E=lima # komentar", "tanpa-sama-dengan", "=kosong", "1BAD=x", "F=\"", "G="));
        assertEquals("1", m.get("A"));
        assertEquals("dua", m.get("B"));
        assertEquals("tiga # bukan komentar", m.get("C"));
        assertEquals("empat", m.get("D"));
        assertEquals("lima", m.get("E"));
        assertEquals("\"", m.get("F"));
        assertEquals("", m.get("G"));
        assertFalse(m.containsKey("1BAD"));
        assertEquals(7, m.size());
    }

    @Test
    void parseStripsLeadingBom() {
        assertEquals("1", DotEnv.parse(List.of("﻿X=1")).get("X"));
    }

    @Test
    void loadAppliesOnlyMissingKeys(@TempDir Path dir) throws Exception {
        Path file = dir.resolve(".env");
        Files.writeString(file, "KEEP=file\nNEW=baru\n");
        Map<String, String> target = new HashMap<>();
        int applied = DotEnv.load(file, k -> k.equals("KEEP") ? "os" : null, target::put);
        assertEquals(1, applied);
        assertEquals("baru", target.get("NEW"));
        assertNull(target.get("KEEP"));
    }

    @Test
    void loadIgnoresMissingFileAndNull(@TempDir Path dir) {
        assertEquals(0, DotEnv.load(null, k -> null, (k, v) -> { }));
        assertEquals(0, DotEnv.load(dir.resolve("nope"), k -> null, (k, v) -> { }));
        assertEquals(0, DotEnv.load(dir, k -> null, (k, v) -> { }));
    }

    @Test
    void loadReturnsZeroWhenFileIsNotUtf8(@TempDir Path dir) throws Exception {
        Path file = dir.resolve(".env");
        Files.write(file, new byte[]{(byte) 0xC3, (byte) 0x28});
        assertEquals(0, DotEnv.load(file, k -> null, (k, v) -> { }));
    }

    @Test
    void loadIntoSystemPropertiesSetsValue(@TempDir Path dir) throws Exception {
        String key = "RK_TEST_DOTENV_KEY";
        System.clearProperty(key);
        Path file = dir.resolve(".env");
        Files.writeString(file, key + "=ok\n");
        try {
            assertEquals(1, DotEnv.loadIntoSystemProperties(file));
            assertEquals("ok", System.getProperty(key));
            assertEquals(0, DotEnv.loadIntoSystemProperties(file)); // sudah ada → tidak ditimpa
        } finally {
            System.clearProperty(key);
        }
    }
}

package org.delcom.ifs25016springbootjournal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Tanda kutip tidak berpasangan dan prioritas environment pada berkas .env. */
class DotEnvEdgeCaseTest {

    @TempDir
    Path dir;

    @Test
    void unmatchedQuotesAreKeptAsTheyAre() {
        var values = DotEnv.parse(List.of("A=\"abc", "B='abc\"", "C='abc'", "D=\"", "E=abc'"));
        assertEquals("\"abc", values.get("A"));
        assertEquals("'abc\"", values.get("B"));
        assertEquals("abc", values.get("C"));
        assertEquals("\"", values.get("D"));
        assertEquals("abc'", values.get("E"));
    }

    @Test
    void existingEnvironmentAndPropertiesWin() throws IOException {
        String key = "REFLEKSIKU_UJI_DOTENV";
        String fromEnvironment = "PATH"; // selalu ada di Windows maupun Linux
        Path file = Files.writeString(dir.resolve(".env"), key + "=satu\n" + fromEnvironment + "=ditimpa\n");
        try {
            assertEquals(1, DotEnv.loadIntoSystemProperties(file));
            assertEquals("satu", System.getProperty(key));
            assertNull(System.getProperty(fromEnvironment));
            assertEquals(0, DotEnv.loadIntoSystemProperties(file));
        } finally {
            System.clearProperty(key);
        }
    }
}

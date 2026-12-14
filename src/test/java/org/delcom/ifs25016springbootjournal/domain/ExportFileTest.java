package org.delcom.ifs25016springbootjournal.domain;

import org.delcom.ifs25016springbootjournal.domain.model.Insights.ExportFile;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class ExportFileTest {

    private static ExportFile file(String name, String mime, int firstByte, int count) {
        return new ExportFile(name, mime, new byte[]{(byte) firstByte}, count);
    }

    @Test
    void membandingkanIsiBerkasBukanReferensiArray() {
        ExportFile a = file("a.csv", "text/csv", 1, 1);

        assertEquals(a, file("a.csv", "text/csv", 1, 1));
        assertEquals(a.hashCode(), file("a.csv", "text/csv", 1, 1).hashCode());
        assertEquals("ExportFile[filename=a.csv, mime=text/csv, content=[1], entryCount=1]", a.toString());

        assertNotEquals(a, file("b.csv", "text/csv", 1, 1));
        assertNotEquals(a, file("a.csv", "text/plain", 1, 1));
        assertNotEquals(a, file("a.csv", "text/csv", 2, 1));
        assertNotEquals(a, file("a.csv", "text/csv", 1, 2));
        assertNotEquals(a, new Object());
    }
}

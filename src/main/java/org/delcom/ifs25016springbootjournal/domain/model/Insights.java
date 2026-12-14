package org.delcom.ifs25016springbootjournal.domain.model;

import org.delcom.ifs25016springbootjournal.domain.entity.Mood;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Value object untuk fitur wawasan: tren, pemicu, streak, dan Year in Pixels. */
public final class Insights {

    private Insights() {
    }

    /** Satu titik grafik tren; {@code avgScore} null bila tidak ada jurnal ter-analisis pada hari itu. */
    public record TrendPoint(LocalDate date, Double avgScore, int entries) {
    }

    /** Ringkasan tren sebuah periode. {@code weekdayAverages} berindeks 0=Senin..6=Minggu (null bila kosong). */
    public record TrendReport(int days, List<TrendPoint> points, Double average, Double deltaVsPrevious,
                              LocalDate bestDay, LocalDate hardestDay, List<Double> weekdayAverages,
                              Map<Mood, Long> moodCounts, int analyzedEntries) {
    }

    public record TriggerStat(String trigger, int count, double avgScore, Mood dominantMood) {
    }

    public record CategoryStat(String label, int count, double avgScore) {
    }

    public record StreakInfo(int current, int longest, boolean wroteToday, int totalDays, List<Boolean> last7) {
    }

    /** Satu hari pada Year in Pixels; mood dan skor dari rata-rata jurnal hari itu. */
    public record PixelDay(LocalDate date, Mood mood, double avgScore, int entries) {
    }

    public enum ExportFormat {
        CSV("csv", "text/csv"), JSON("json", "application/json"), MARKDOWN("md", "text/markdown");

        private final String extension;
        private final String mime;

        ExportFormat(String extension, String mime) {
            this.extension = extension;
            this.mime = mime;
        }

        public String extension() {
            return extension;
        }

        public String mime() {
            return mime;
        }
    }

    public record ExportFile(String filename, String mime, byte[] content, int entryCount) {

        // Record membandingkan array berdasarkan referensi, jadi isinya dibandingkan sendiri di sini.
        @Override
        public boolean equals(Object other) {
            return other instanceof ExportFile file
                    && entryCount == file.entryCount
                    && Objects.equals(filename, file.filename)
                    && Objects.equals(mime, file.mime)
                    && Arrays.equals(content, file.content);
        }

        @Override
        public int hashCode() {
            return 31 * Objects.hash(filename, mime, entryCount) + Arrays.hashCode(content);
        }

        @Override
        public String toString() {
            return "ExportFile[filename=" + filename + ", mime=" + mime
                    + ", content=" + Arrays.toString(content) + ", entryCount=" + entryCount + "]";
        }
    }
}

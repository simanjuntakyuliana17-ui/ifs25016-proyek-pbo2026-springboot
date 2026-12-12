package org.delcom.ifs25016springbootjournal.domain.model;

import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.entity.StreakBadge;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Struktur data hasil use case untuk grafik tren, streak, dan Year in Pixels. */
public final class InsightModels {

    private InsightModels() {
    }

    // ---------------- tren mood ----------------

    public enum Direction { UP, DOWN, STABLE }

    /**
     * Satu hari pada grafik tren.
     *
     * @param averageScore rata-rata skor mood semua jurnal ter-analisis pada hari itu (1-5)
     * @param lastMood     mood jurnal ter-analisis terakhir pada hari itu (untuk warna titik)
     */
    public record TrendPoint(LocalDate date, double averageScore, int entryCount, Mood lastMood) {
    }

    /**
     * Tren skor mood pada {@code days} hari terakhir, dibandingkan dengan periode sebelumnya yang sama
     * panjang. Hari tanpa jurnal ter-analisis tidak punya titik.
     */
    public record MoodTrend(int days, LocalDate from, LocalDate to, List<TrendPoint> points,
                            int analyzedEntries, double averageScore,
                            int previousEntries, double previousAverage,
                            TrendPoint best, TrendPoint worst) {

        /** Selisih rata-rata (dalam skor) yang masih dianggap "stabil". */
        public static final double STABLE_BAND = 0.2;

        public boolean isEmpty() {
            return analyzedEntries == 0;
        }

        /** Perbandingan hanya bermakna bila kedua periode sama-sama punya jurnal ter-analisis. */
        public boolean hasComparison() {
            return analyzedEntries > 0 && previousEntries > 0;
        }

        /** Selisih rata-rata periode ini terhadap periode sebelumnya; 0 bila tidak ada pembanding. */
        public double change() {
            return hasComparison() ? averageScore - previousAverage : 0.0;
        }

        public Direction direction() {
            double change = change();
            if (change > STABLE_BAND) {
                return Direction.UP;
            }
            if (change < -STABLE_BAND) {
                return Direction.DOWN;
            }
            return Direction.STABLE;
        }
    }

    // ---------------- streak ----------------

    /** Pesan pengingat di beranda. */
    public enum Reminder {
        /** Sudah menulis hari ini. */
        NONE,
        /** Streak hidup tetapi hari ini belum menulis. */
        KEEP_STREAK,
        /** Pernah menulis, streak sudah terputus. */
        RESTART,
        /** Belum pernah menulis. */
        WELCOME
    }

    public record BadgeStatus(StreakBadge badge, boolean earned) {
    }

    /**
     * @param nextBadge lencana berikutnya untuk streak sekarang; null bila semua sudah terlampaui
     */
    public record StreakStats(int current, int longest, boolean writtenToday, LocalDate lastEntryDate,
                              StreakBadge nextBadge, int daysToNextBadge,
                              List<BadgeStatus> badges, Reminder reminder) {

        /** Persen perjalanan menuju lencana berikutnya (100 bila tidak ada lagi). */
        public int progressPercent() {
            return nextBadge == null ? 100 : current * 100 / nextBadge.days();
        }
    }

    // ---------------- Year in Pixels ----------------

    /**
     * Satu hari pada Year in Pixels.
     *
     * @param mood   mood jurnal ter-analisis terakhir pada hari itu; null bila tidak ada
     * @param future true bila tanggalnya setelah hari ini
     */
    public record PixelDay(LocalDate date, Mood mood, int entryCount, boolean future) {
    }

    /**
     * @param days lengkap, satu elemen per tanggal sepanjang tahun, urut naik
     */
    public record YearPixels(int year, int earliestYear, int latestYear, List<PixelDay> days,
                             Map<Mood, Long> moodCounts, int writtenDays, int analyzedDays,
                             int longestStreak) {

        public boolean hasPrevious() {
            return year > earliestYear;
        }

        public boolean hasNext() {
            return year < latestYear;
        }

        /** Hari pada {@code date}; tanggal harus berada di tahun ini. */
        public PixelDay on(LocalDate date) {
            return days.get(date.getDayOfYear() - 1);
        }
    }
}

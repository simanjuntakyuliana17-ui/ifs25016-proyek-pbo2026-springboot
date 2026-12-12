package org.delcom.ifs25016springbootjournal.domain.entity;

import java.util.Optional;

/**
 * Lencana pencapaian untuk streak menulis (hari berturut-turut). Sekali diraih, lencana tetap
 * dimiliki walau streak kemudian terputus, karena dihitung dari streak terpanjang.
 */
public enum StreakBadge {
    SPARK(3, "Percikan"),
    WEEK(7, "Seminggu Penuh"),
    FORTNIGHT(14, "Dua Minggu Konsisten"),
    MONTH(30, "Sebulan Setia"),
    TWO_MONTHS(60, "Dua Bulan Tangguh"),
    HUNDRED(100, "Seratus Hari"),
    HALF_YEAR(180, "Setengah Tahun"),
    YEAR(365, "Setahun Penuh");

    private final int days;
    private final String title;

    StreakBadge(int days, String title) {
        this.days = days;
        this.title = title;
    }

    public int days() {
        return days;
    }

    public String title() {
        return title;
    }

    /** Lencana terdekat yang butuh streak lebih panjang dari {@code streak}; kosong bila semua sudah terlampaui. */
    public static Optional<StreakBadge> nextAfter(int streak) {
        for (StreakBadge badge : values()) {
            if (badge.days > streak) {
                return Optional.of(badge);
            }
        }
        return Optional.empty();
    }
}

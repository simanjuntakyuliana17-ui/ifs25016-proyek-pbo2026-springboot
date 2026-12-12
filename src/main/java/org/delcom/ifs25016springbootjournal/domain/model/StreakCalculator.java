package org.delcom.ifs25016springbootjournal.domain.model;

import java.time.LocalDate;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;

/** Aturan hitung streak: hari-hari berturut-turut yang punya minimal satu jurnal. */
public final class StreakCalculator {

    private StreakCalculator() {
    }

    /**
     * Streak yang sedang berjalan. Bila hari ini belum menulis, streak tetap hidup selama kemarin
     * menulis (pengguna masih punya sisa hari ini untuk menyelamatkannya); lebih lama dari itu, 0.
     */
    public static int current(Collection<LocalDate> entryDates, LocalDate today) {
        Set<LocalDate> dates = new HashSet<>(entryDates);
        LocalDate cursor = dates.contains(today) ? today : today.minusDays(1);
        int days = 0;
        while (dates.contains(cursor)) {
            days++;
            cursor = cursor.minusDays(1);
        }
        return days;
    }

    /** Rentetan hari berturut-turut terpanjang pada kumpulan tanggal (urutan dan duplikat tidak masalah). */
    public static int longest(Collection<LocalDate> entryDates) {
        int best = 0;
        int run = 0;
        LocalDate previous = null;
        for (LocalDate date : new TreeSet<>(entryDates)) {
            run = previous != null && previous.plusDays(1).equals(date) ? run + 1 : 1;
            best = Math.max(best, run);
            previous = date;
        }
        return best;
    }
}

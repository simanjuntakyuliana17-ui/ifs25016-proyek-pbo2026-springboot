package org.delcom.ifs25016springbootjournal.adapter.presenter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Format tanggal berbahasa Indonesia. */
public final class DateFormatter {

    private static final Locale ID = Locale.forLanguageTag("id-ID");
    private static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", ID);
    private static final DateTimeFormatter DAY_MONTH = DateTimeFormatter.ofPattern("d MMM", ID);
    private static final DateTimeFormatter DAY_SHORT = DateTimeFormatter.ofPattern("EEE d MMM", ID);
    private static final DateTimeFormatter MONTH_YEAR = DateTimeFormatter.ofPattern("MMM yyyy", ID);
    private static final DateTimeFormatter DAY_MONTH_YEAR = DateTimeFormatter.ofPattern("d MMM yyyy", ID);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", ID);

    private DateFormatter() {
    }

    /** "Selasa, 8 Desember 2026" */
    public static String full(LocalDate date) {
        return FULL.format(date);
    }

    /** "8 Des" */
    public static String dayMonth(LocalDate date) {
        return DAY_MONTH.format(date);
    }

    /** "Sen 7 Des" */
    public static String dayShort(LocalDate date) {
        return DAY_SHORT.format(date);
    }

    /** "Des 2026" */
    public static String monthYear(LocalDate date) {
        return MONTH_YEAR.format(date);
    }

    /** "8 Des 2026" */
    public static String dayMonthYear(LocalDate date) {
        return DAY_MONTH_YEAR.format(date);
    }

    /** "8 Des 2026, 15:44" */
    public static String dateTime(LocalDateTime time) {
        return DATE_TIME.format(time);
    }

    /** "8 – 14 Des 2026" atau "29 Des – 4 Jan 2027" bila melewati bulan/tahun. */
    public static String weekRange(LocalDate start) {
        LocalDate end = start.plusDays(6);
        if (start.getYear() != end.getYear()) {
            return dayMonthYear(start) + " – " + dayMonthYear(end);
        }
        if (start.getMonth() != end.getMonth()) {
            return dayMonth(start) + " – " + dayMonthYear(end);
        }
        return start.getDayOfMonth() + " – " + dayMonthYear(end);
    }
}

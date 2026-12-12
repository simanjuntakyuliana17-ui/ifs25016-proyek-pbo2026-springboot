package org.delcom.ifs25016springbootjournal.adapter.presenter;

import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.Direction;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.MoodTrend;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.PixelDay;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.StreakStats;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.TrendPoint;

import java.util.Locale;

/** Teks berbahasa Indonesia untuk grafik tren, streak, dan Year in Pixels. */
public final class InsightPresenter {

    private static final Locale ID = Locale.forLanguageTag("id-ID");

    private InsightPresenter() {
    }

    /** Skor dengan satu desimal dan koma: "3,5". */
    public static String score(double value) {
        return String.format(ID, "%.1f", value);
    }

    public static String directionLabel(Direction direction) {
        return switch (direction) {
            case UP -> "▲ Membaik";
            case DOWN -> "▼ Menurun";
            case STABLE -> "▬ Stabil";
        };
    }

    /** "+0,6 dibanding 30 hari sebelumnya"; selisih dibulatkan ke satu desimal agar tanda tidak menyesatkan. */
    public static String changeText(MoodTrend trend) {
        if (!trend.hasComparison()) {
            return "Belum ada periode pembanding";
        }
        double rounded = Math.round(trend.change() * 10.0) / 10.0;
        String sign = rounded > 0 ? "+" : rounded < 0 ? "−" : "±";
        return sign + score(Math.abs(rounded)) + " dibanding " + trend.days() + " hari sebelumnya";
    }

    /** "8 Des · 4,5", atau "–" bila tidak ada hari yang cocok. */
    public static String dayScore(TrendPoint point) {
        if (point == null) {
            return "–";
        }
        return DateFormatter.dayMonth(point.date()) + " · " + score(point.averageScore());
    }

    /** Pesan pengingat; null bila tidak perlu menampilkan apa pun. */
    public static String reminderText(StreakStats stats) {
        return switch (stats.reminder()) {
            case NONE -> null;
            case KEEP_STREAK -> "🔥 Streak " + stats.current()
                    + " hari masih menyala. Tulis jurnal hari ini supaya tidak terputus.";
            case RESTART -> "Streakmu sempat terputus, dan itu tidak apa-apa. "
                    + "Hari ini waktu yang pas untuk mulai lagi.";
            case WELCOME -> "Mulai kebiasaan barumu: tulis jurnal pertamamu hari ini.";
        };
    }

    public static String nextBadgeText(StreakStats stats) {
        if (stats.nextBadge() == null) {
            return "Semua lencana streak sudah kamu raih. Luar biasa! 🎉";
        }
        return "Berikutnya: " + stats.nextBadge().title() + " · " + stats.daysToNextBadge() + " hari lagi";
    }

    /** Keterangan satu sel Year in Pixels. */
    public static String pixelTooltip(PixelDay day) {
        String date = DateFormatter.dayMonthYear(day.date());
        if (day.future()) {
            return date;
        }
        if (day.mood() != null) {
            return date + " · " + MoodPresenter.label(day.mood()) + " · " + entries(day.entryCount());
        }
        if (day.entryCount() > 0) {
            return date + " · " + entries(day.entryCount()) + ", belum dianalisis";
        }
        return date + " · Belum ada jurnal";
    }

    private static String entries(int count) {
        return count + " jurnal";
    }
}

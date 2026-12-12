package org.delcom.ifs25016springbootjournal.framework.view.components;

import com.vaadin.flow.component.html.Div;
import org.delcom.ifs25016springbootjournal.adapter.presenter.DateFormatter;
import org.delcom.ifs25016springbootjournal.adapter.presenter.MoodPresenter;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.model.ViewModels.DayMood;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

/**
 * Grafik perubahan mood berupa SVG murni (tanpa library JS). Isi SVG hanya terdiri dari angka dan
 * label dari enum/format tanggal, tidak pernah teks bebas pengguna, sehingga aman disisipkan sebagai HTML.
 */
public final class MoodCharts {

    private static final int WIDTH = 640;
    private static final int HEIGHT = 262;
    private static final int LEFT = 104;
    private static final int RIGHT = 20;
    private static final int TOP = 20;
    private static final int ROW = 36;

    private MoodCharts() {
    }

    /**
     * Garis perubahan mood harian. Sumbu Y mengikuti urutan {@link Mood} (paling positif di atas),
     * sumbu X adalah {@code days} hari terakhir sampai {@code today}.
     */
    public static Div timeline(List<DayMood> points, LocalDate today, int days) {
        LocalDate start = today.minusDays(days - 1L);
        Mood[] moods = Mood.values();
        int plotWidth = WIDTH - LEFT - RIGHT;

        StringBuilder svg = new StringBuilder();
        svg.append("<svg class=\"rk-chart\" viewBox=\"0 0 ").append(WIDTH).append(' ').append(HEIGHT)
                .append("\" role=\"img\" aria-label=\"Grafik perubahan mood ").append(days).append(" hari terakhir\">");

        for (int i = 0; i < moods.length; i++) {
            int y = TOP + i * ROW;
            svg.append("<line class=\"grid\" x1=\"").append(LEFT).append("\" x2=\"").append(WIDTH - RIGHT)
                    .append("\" y1=\"").append(y).append("\" y2=\"").append(y).append("\"/>");
            svg.append("<text class=\"axis\" x=\"").append(LEFT - 12).append("\" y=\"").append(y + 4)
                    .append("\" text-anchor=\"end\">").append(MoodPresenter.emoji(moods[i])).append(' ')
                    .append(MoodPresenter.label(moods[i])).append("</text>");
        }

        StringBuilder path = new StringBuilder();
        StringBuilder dots = new StringBuilder();
        for (DayMood p : points) {
            long offset = ChronoUnit.DAYS.between(start, p.date());
            if (offset < 0 || offset >= days) {
                continue;
            }
            double x = LEFT + (days == 1 ? plotWidth / 2.0 : offset * plotWidth / (days - 1.0));
            double y = TOP + p.mood().ordinal() * (double) ROW;
            path.append(path.length() == 0 ? "" : " ").append(num(x)).append(',').append(num(y));
            dots.append("<circle class=\"dot ").append(MoodPresenter.cssClass(p.mood())).append("\" cx=\"")
                    .append(num(x)).append("\" cy=\"").append(num(y)).append("\" r=\"7\"><title>")
                    .append(DateFormatter.dayMonth(p.date())).append(": ").append(MoodPresenter.label(p.mood()))
                    .append("</title></circle>");
        }
        if (path.indexOf(" ") > 0) {
            svg.append("<polyline class=\"path\" points=\"").append(path).append("\"/>");
        }
        svg.append(dots);

        int labelY = TOP + (moods.length - 1) * ROW + 30;
        LocalDate mid = start.plusDays(days / 2L);
        svg.append(axisLabel(LEFT, labelY, "start", DateFormatter.dayMonth(start)));
        svg.append(axisLabel(LEFT + plotWidth / 2, labelY, "middle", DateFormatter.dayMonth(mid)));
        svg.append(axisLabel(WIDTH - RIGHT, labelY, "end", DateFormatter.dayMonth(today)));
        svg.append("</svg>");

        Div holder = new Div();
        holder.getElement().setProperty("innerHTML", svg.toString());
        return holder;
    }

    private static String axisLabel(int x, int y, String anchor, String text) {
        return "<text class=\"axis\" x=\"" + x + "\" y=\"" + y + "\" text-anchor=\"" + anchor + "\">" + text + "</text>";
    }

    private static String num(double v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }
}

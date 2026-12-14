package org.delcom.ifs25016springbootjournal.framework.view.components;

import com.vaadin.flow.component.Html;
import org.delcom.ifs25016springbootjournal.adapter.presenter.DateFormatter;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.TrendPoint;

import java.util.List;
import java.util.Locale;

/** Grafik garis skor suasana hati (1-5) sebagai SVG inline. Hari tanpa jurnal dilewati garisnya. */
public final class TrendChart {

    private static final int W = 760;
    private static final int H = 280;
    private static final int LEFT = 54;
    private static final int RIGHT = 16;
    private static final int TOP = 16;
    private static final int BOTTOM = 36;
    private static final String[] FACES = {"", "😢", "😟", "😐", "🙂", "😄"};

    private TrendChart() {
    }

    public static Html create(List<TrendPoint> points) {
        int n = points.size();
        double plotW = (double) W - LEFT - RIGHT;
        double plotH = (double) H - TOP - BOTTOM;
        StringBuilder svg = new StringBuilder();
        svg.append("<div class=\"rk-trend\"><svg viewBox=\"0 0 ").append(W).append(' ').append(H)
                .append("\" role=\"img\" aria-label=\"Grafik tren skor suasana hati\" preserveAspectRatio=\"xMidYMid meet\">");
        for (int s = 1; s <= 5; s++) {
            double y = y(s, plotH);
            svg.append("<line x1=\"").append(LEFT).append("\" x2=\"").append(W - RIGHT).append("\" y1=\"").append(f(y))
                    .append("\" y2=\"").append(f(y)).append("\" class=\"grid\"/>");
            svg.append("<text x=\"").append(LEFT - 10).append("\" y=\"").append(f(y + 5))
                    .append("\" text-anchor=\"end\" class=\"axis\">").append(FACES[s]).append("</text>");
        }
        StringBuilder line = new StringBuilder();
        StringBuilder dots = new StringBuilder();
        double firstX = -1;
        double lastX = -1;
        for (int i = 0; i < n; i++) {
            TrendPoint p = points.get(i);
            if (p.avgScore() == null) {
                continue;
            }
            double x = n == 1 ? LEFT + plotW / 2 : LEFT + plotW * i / (n - 1);
            double y = y(p.avgScore(), plotH);
            line.append(line.length() == 0 ? "M" : "L").append(f(x)).append(' ').append(f(y)).append(' ');
            if (firstX < 0) {
                firstX = x;
            }
            lastX = x;
            dots.append("<circle cx=\"").append(f(x)).append("\" cy=\"").append(f(y)).append("\" r=\"4.5\" class=\"dot\"><title>")
                    .append(DateFormatter.dayMonth(p.date())).append(": ").append(String.format(Locale.ROOT, "%.1f", p.avgScore()))
                    .append("/5").append("</title></circle>");
        }
        if (line.length() > 0) {
            String base = f(TOP + plotH);
            svg.append("<path d=\"").append(line).append("L").append(f(lastX)).append(' ').append(base).append(" L")
                    .append(f(firstX)).append(' ').append(base).append(" Z\" class=\"area\"/>");
            svg.append("<path d=\"").append(line).append("\" class=\"line\"/>").append(dots);
        }
        int[] labelIdx = n <= 1 ? new int[]{0} : new int[]{0, n / 2, n - 1};
        for (int idx : labelIdx) {
            double x = n == 1 ? LEFT + plotW / 2 : LEFT + plotW * idx / (n - 1);
            String anchor = idx == 0 ? "start" : idx == n - 1 ? "end" : "middle";
            svg.append("<text x=\"").append(f(x)).append("\" y=\"").append(H - 10).append("\" text-anchor=\"").append(anchor)
                    .append("\" class=\"axis small\">").append(DateFormatter.dayMonth(points.get(idx).date())).append("</text>");
        }
        svg.append("</svg></div>");
        return new Html(svg.toString());
    }

    private static double y(double score, double plotH) {
        return TOP + plotH * (5 - score) / 4.0;
    }

    private static String f(double v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }
}

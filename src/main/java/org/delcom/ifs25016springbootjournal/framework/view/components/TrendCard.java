package org.delcom.ifs25016springbootjournal.framework.view.components;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.NativeButton;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import org.delcom.ifs25016springbootjournal.adapter.presenter.InsightPresenter;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.MoodTrend;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.TrendPoint;
import org.delcom.ifs25016springbootjournal.usecase.MoodHistoryUseCase;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Kartu "Tren mood" di beranda: pilih rentang 7/30/90 hari, grafik dan ringkasannya diganti di tempat. */
public class TrendCard extends Div {

    private final MoodHistoryUseCase history;
    private final int userId;
    private final Div body = new Div();
    private final Map<Integer, NativeButton> buttons = new LinkedHashMap<>();

    public TrendCard(MoodHistoryUseCase history, int userId, int initialDays) {
        this.history = history;
        this.userId = userId;
        addClassName("rk-card");

        Span title = new Span("Tren mood");
        title.addClassName("rk-card-title");
        Span sub = new Span("Rata-rata skor harian, skala 1 sampai 5");
        sub.addClassName("rk-card-sub");
        Div heading = new Div(title, new Div(sub));

        Div filter = new Div();
        filter.addClassName("rk-filter");
        filter.getElement().setAttribute("role", "group");
        filter.getElement().setAttribute("aria-label", "Rentang waktu tren");
        for (int range : MoodHistoryUseCase.TREND_RANGES) {
            NativeButton button = new NativeButton(range + " hari");
            button.addClickListener(e -> select(range));
            buttons.put(range, button);
            filter.add(button);
        }

        Div head = new Div(heading, filter);
        head.addClassName("rk-card-head");
        add(head, body);
        select(initialDays);
    }

    private void select(int days) {
        buttons.forEach((range, button) -> setSelected(button, range == days));
        render(days);
    }

    private void render(int days) {
        body.removeAll();
        MoodTrend trend = history.trend(userId, days);
        if (trend.isEmpty()) {
            Paragraph hint = new Paragraph("Belum ada jurnal yang dianalisis pada " + days
                    + " hari terakhir. Grafik muncul setelah jurnalmu dianalisis.");
            hint.addClassName("rk-note");
            body.add(hint);
            return;
        }
        body.add(summary(trend), TrendChart.create(dailyPoints(trend)));
    }

    /** Satu titik per hari; hari tanpa jurnal bernilai null agar jarak antarhari di grafik tetap benar. */
    private static List<TrendPoint> dailyPoints(MoodTrend trend) {
        Map<LocalDate, Double> scores = new LinkedHashMap<>();
        Map<LocalDate, Integer> counts = new LinkedHashMap<>();
        trend.points().forEach(p -> {
            scores.put(p.date(), p.averageScore());
            counts.put(p.date(), p.entryCount());
        });
        return trend.from().datesUntil(trend.to().plusDays(1))
                .map(d -> new TrendPoint(d, scores.get(d), counts.getOrDefault(d, 0)))
                .toList();
    }

    private static Div summary(MoodTrend trend) {
        Div row = new Div(
                tile("Rata-rata", InsightPresenter.score(trend.averageScore()) + " / 5",
                        trend.analyzedEntries() + " jurnal dianalisis"),
                tile(InsightPresenter.directionLabel(trend.direction()), InsightPresenter.changeText(trend), null),
                tile("Hari terbaik", InsightPresenter.dayScore(trend.best()), null),
                tile("Hari terberat", InsightPresenter.dayScore(trend.worst()), null));
        row.addClassName("rk-trend-stats");
        return row;
    }

    private static Div tile(String label, String value, String note) {
        Span l = new Span(label);
        l.addClassName("rk-trend-label");
        Span v = new Span(value);
        v.addClassName("rk-trend-value");
        Div tile = new Div(l, v);
        if (note != null) {
            Span n = new Span(note);
            n.addClassName("rk-trend-note");
            tile.add(n);
        }
        tile.addClassName("rk-trend-tile");
        return tile;
    }

    private static void setSelected(NativeButton button, boolean selected) {
        if (selected) {
            button.getElement().setAttribute("selected", "");
        } else {
            button.getElement().removeAttribute("selected");
        }
        button.getElement().setAttribute("aria-pressed", String.valueOf(selected));
    }
}

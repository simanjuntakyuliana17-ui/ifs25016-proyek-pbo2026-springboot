package org.delcom.ifs25016springbootjournal.framework.view;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.NativeButton;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25016springbootjournal.adapter.presenter.DateFormatter;
import org.delcom.ifs25016springbootjournal.adapter.presenter.MoodPresenter;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.CategoryStat;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.TrendReport;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.TriggerStat;
import org.delcom.ifs25016springbootjournal.framework.auth.AuthSession;
import org.delcom.ifs25016springbootjournal.framework.view.components.AbstractPage;
import org.delcom.ifs25016springbootjournal.framework.view.components.TrendChart;
import org.delcom.ifs25016springbootjournal.framework.view.components.Widgets;
import org.delcom.ifs25016springbootjournal.usecase.InsightsUseCase;

import java.util.List;
import java.util.Locale;

/** Grafik tren mood, hari terbaik/terberat, pola per hari dalam seminggu, dan faktor pemicu. */
@Route(value = "insights", layout = MainLayout.class)
@PageTitle("Wawasan · RefleksiKu")
public class InsightsView extends AbstractPage {

    private static final int[] RANGES = {7, 14, 30, 90};
    private static final String[] WEEKDAYS = {"Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu"};

    private final InsightsUseCase insights;
    private int days = 14;

    public InsightsView(AuthSession auth, InsightsUseCase insights) {
        super(auth);
        this.insights = insights;
    }

    @Override
    protected void render(User user) {
        int userId = user.getId();
        Button write = Widgets.tertiary("Lihat Year in Pixels", VaadinIcon.GRID_SMALL);
        write.addClickListener(e -> UI.getCurrent().navigate(PixelsView.class));
        add(pageHead("Wawasan", "Pola suasana hatimu dari waktu ke waktu, dan apa saja yang memengaruhinya.", write));

        Div ranges = new Div();
        ranges.addClassName("rk-filter");
        ranges.getElement().setAttribute("role", "group");
        ranges.getElement().setAttribute("aria-label", "Rentang waktu");
        for (int r : RANGES) {
            NativeButton b = new NativeButton(r + " hari");
            if (r == days) {
                b.getElement().setAttribute("selected", "");
            }
            b.getElement().setAttribute("aria-pressed", String.valueOf(r == days));
            b.addClickListener(e -> {
                days = r;
                reload();
            });
            ranges.add(b);
        }
        add(ranges);

        TrendReport t = insights.trend(userId, days);
        if (t.analyzedEntries() == 0) {
            add(Widgets.emptyState(VaadinIcon.CHART_LINE, "Belum ada data untuk dibuat grafik",
                    "Tulis jurnal dan minta AI menganalisisnya. Grafik tren muncul setelah ada hasil analisis di rentang ini.",
                    null));
            return;
        }

        Div stats = new Div(
                Widgets.statCard(String.format(Locale.ROOT, "%.1f / 5", t.average()), "Rata-rata skor " + days + " hari"),
                Widgets.statCard(delta(t), "Dibanding periode sebelumnya"),
                Widgets.statCard(t.bestDay() == null ? "–" : DateFormatter.dayMonth(t.bestDay()), "Hari terbaik"),
                Widgets.statCard(t.hardestDay() == null ? "–" : DateFormatter.dayMonth(t.hardestDay()), "Hari terberat"));
        stats.addClassName("rk-stats");
        stats.getStyle().set("margin-top", "16px");
        add(stats);

        Div chart = Widgets.card("Grafik tren mood", "Skor 1 (berat) sampai 5 (sangat baik), rata-rata per hari",
                TrendChart.create(t.points()));
        chart.getStyle().set("margin-top", "20px");
        add(chart);

        Div grid = new Div(weekdayCard(t), Widgets.card("Komposisi mood", days + " hari terakhir", Widgets.moodBars(t.moodCounts())));
        grid.addClassName("rk-grid-2");
        grid.getStyle().set("margin-top", "20px");
        add(grid);

        add(triggerCard(userId));
    }

    private static String delta(TrendReport t) {
        if (t.deltaVsPrevious() == null) {
            return "–";
        }
        double d = t.deltaVsPrevious();
        if (Math.abs(d) < 0.05) {
            return "Stabil";
        }
        return (d > 0 ? "+" : "") + String.format(Locale.ROOT, "%.1f", d) + (d > 0 ? " ↑" : " ↓");
    }

    private Div weekdayCard(TrendReport t) {
        Div wrap = new Div();
        wrap.addClassName("rk-bars");
        Integer best = null;
        double bestVal = -1;
        for (int i = 0; i < 7; i++) {
            Double v = t.weekdayAverages().get(i);
            if (v != null && v > bestVal) {
                bestVal = v;
                best = i;
            }
        }
        for (int i = 0; i < 7; i++) {
            Double v = t.weekdayAverages().get(i);
            Div row = new Div();
            row.addClassName("rk-bar-row");
            Div label = new Div(new Span(WEEKDAYS[i]));
            label.addClassName("rk-bar-label");
            Div fill = new Div();
            fill.addClassName("rk-bar-fill");
            fill.getStyle().set("width", v == null ? "0%" : (v * 20) + "%");
            Div track = new Div(fill);
            track.addClassName("rk-bar-track");
            Div number = new Div(new Span(v == null ? "–" : String.format(Locale.ROOT, "%.1f", v)));
            number.addClassName("rk-bar-count");
            row.add(label, track, number);
            wrap.add(row);
        }
        Paragraph hint = new Paragraph(best == null ? "" : "Harimu cenderung paling baik pada hari " + WEEKDAYS[best] + ".");
        hint.addClassName("rk-note");
        return Widgets.card("Pola per hari", "Rata-rata skor tiap hari dalam seminggu", wrap, hint);
    }

    private Div triggerCard(int userId) {
        List<TriggerStat> stats = insights.triggers(userId, days);
        Div body = new Div();
        if (stats.isEmpty()) {
            Paragraph p = new Paragraph("Belum ada faktor pemicu. Pilih faktor saat menulis jurnal, atau biarkan AI mendeteksinya.");
            p.addClassName("rk-note");
            body.add(p);
        } else {
            Div list = new Div();
            list.addClassName("rk-trigger-list");
            for (TriggerStat s : stats.stream().limit(8).toList()) {
                Div row = new Div();
                row.addClassNames("rk-trigger-row", MoodPresenter.cssClass(s.dominantMood()));
                Span name = new Span("⚡ " + s.trigger());
                name.addClassName("name");
                Span meta = new Span(s.count() + "x · rata-rata " + String.format(Locale.ROOT, "%.1f", s.avgScore()) + "/5");
                meta.addClassName("meta");
                row.add(name, meta, Widgets.moodChip(s.dominantMood(), false));
                list.add(row);
            }
            body.add(list);
            stats.stream().filter(s -> s.count() >= 2).min((a, b) -> Double.compare(a.avgScore(), b.avgScore()))
                    .ifPresent(worst -> {
                        Paragraph tip = new Paragraph("Hari-hari dengan “" + worst.trigger() + "” cenderung paling berat (rata-rata "
                                + String.format(Locale.ROOT, "%.1f", worst.avgScore()) + "/5). Mungkin layak dipikirkan cara menyiasatinya.");
                        tip.addClassName("rk-insight-tip");
                        body.add(tip);
                    });
        }
        Div card = Widgets.card("Faktor pemicu", "Hal yang paling sering menyertai suasana hatimu", body);
        List<CategoryStat> cats = insights.categories(userId, days);
        if (!cats.isEmpty()) {
            Div catList = new Div();
            catList.addClassName("rk-trigger-list");
            for (CategoryStat c : cats) {
                Div row = new Div();
                row.addClassName("rk-trigger-row");
                Span name = new Span(c.label());
                name.addClassName("name");
                Span meta = new Span(c.count() + " jurnal · rata-rata " + String.format(Locale.ROOT, "%.1f", c.avgScore()) + "/5");
                meta.addClassName("meta");
                row.add(name, meta);
                catList.add(row);
            }
            card.add(new Paragraph("Per kategori jurnal"), catList);
        }
        card.getStyle().set("margin-top", "20px");
        return card;
    }
}

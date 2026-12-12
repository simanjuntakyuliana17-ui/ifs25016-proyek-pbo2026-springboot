package org.delcom.ifs25016springbootjournal.framework.view.components;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import org.delcom.ifs25016springbootjournal.adapter.presenter.InsightPresenter;
import org.delcom.ifs25016springbootjournal.adapter.presenter.MoodPresenter;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.PixelDay;
import org.delcom.ifs25016springbootjournal.domain.model.InsightModels.YearPixels;

import java.time.LocalDate;
import java.time.YearMonth;

/** Kisi Year in Pixels: bulan sebagai kolom, tanggal sebagai baris, satu sel berwarna per hari. */
public final class PixelGrid {

    private static final String[] MONTHS = {"Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt",
            "Nov", "Des"};

    private PixelGrid() {
    }

    public static Div create(YearPixels data) {
        Div grid = new Div();
        grid.addClassName("rk-pixels");
        grid.getElement().setAttribute("role", "group");
        grid.getElement().setAttribute("aria-label", "Year in Pixels tahun " + data.year());

        grid.add(label("", "rk-pixel-corner"));
        for (String month : MONTHS) {
            grid.add(label(month, "rk-pixel-month"));
        }
        for (int day = 1; day <= 31; day++) {
            grid.add(label(String.valueOf(day), "rk-pixel-day"));
            for (int month = 1; month <= 12; month++) {
                if (day > YearMonth.of(data.year(), month).lengthOfMonth()) {
                    grid.add(label("", "rk-pixel-void"));
                } else {
                    grid.add(cell(data.on(LocalDate.of(data.year(), month, day))));
                }
            }
        }

        Div wrap = new Div(grid);
        wrap.addClassName("rk-pixels-wrap");
        return wrap;
    }

    /** Penjelasan warna: satu pil per mood, ditambah sel belum dianalisis dan kosong. */
    public static Div legend() {
        Div legend = new Div();
        legend.addClassName("rk-legend");
        for (Mood mood : Mood.values()) {
            legend.add(Widgets.moodChip(mood, false));
        }
        legend.add(legendItem("written", "Ada jurnal, belum dianalisis"));
        legend.add(legendItem("blank", "Belum ada jurnal"));
        return legend;
    }

    private static Div cell(PixelDay day) {
        Div cell = new Div();
        cell.addClassName("rk-pixel");
        String tooltip = InsightPresenter.pixelTooltip(day);
        cell.getElement().setAttribute("title", tooltip);
        cell.getElement().setAttribute("role", "img");
        cell.getElement().setAttribute("aria-label", tooltip);
        if (day.future()) {
            cell.addClassName("future");
        } else if (day.mood() != null) {
            cell.addClassNames("has-mood", MoodPresenter.cssClass(day.mood()));
            Span emoji = new Span(MoodPresenter.emoji(day.mood()));
            emoji.getElement().setAttribute("aria-hidden", "true");
            cell.add(emoji);
        } else if (day.entryCount() > 0) {
            cell.addClassName("written");
        }
        return cell;
    }

    private static Div label(String text, String cssClass) {
        Div div = new Div();
        div.addClassName(cssClass);
        if (!text.isEmpty()) {
            div.setText(text);
        }
        return div;
    }

    private static Span legendItem(String sampleClass, String text) {
        Span sample = new Span();
        sample.addClassNames("rk-legend-sample", sampleClass);
        Span item = new Span(sample, new Span(text));
        item.addClassName("rk-legend-item");
        return item;
    }
}

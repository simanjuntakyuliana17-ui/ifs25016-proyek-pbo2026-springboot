package org.delcom.ifs25016springbootjournal.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.NativeButton;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25016springbootjournal.adapter.presenter.DateFormatter;
import org.delcom.ifs25016springbootjournal.adapter.presenter.MoodPresenter;
import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.PixelDay;
import org.delcom.ifs25016springbootjournal.framework.auth.AuthSession;
import org.delcom.ifs25016springbootjournal.framework.view.components.AbstractPage;
import org.delcom.ifs25016springbootjournal.framework.view.components.EntryCard;
import org.delcom.ifs25016springbootjournal.framework.view.components.JournalDialogs;
import org.delcom.ifs25016springbootjournal.framework.view.components.Widgets;
import org.delcom.ifs25016springbootjournal.usecase.InsightsUseCase;
import org.delcom.ifs25016springbootjournal.usecase.JournalUseCase;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Year in Pixels: satu kotak per hari dalam setahun, diwarnai sesuai mood hari itu. */
@Route(value = "pixels", layout = MainLayout.class)
@PageTitle("Year in Pixels · RefleksiKu")
public class PixelsView extends AbstractPage {

    private static final String[] MONTHS = {"Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des"};

    private final InsightsUseCase insights;
    private final JournalUseCase journals;
    private final JournalDialogs dialogs;
    private final Clock clock;
    private int year;

    public PixelsView(AuthSession auth, InsightsUseCase insights, JournalUseCase journals, JournalDialogs dialogs, Clock clock) {
        super(auth);
        this.insights = insights;
        this.journals = journals;
        this.dialogs = dialogs;
        this.clock = clock;
    }

    @Override
    protected void render(User user) {
        int userId = user.getId();
        LocalDate today = LocalDate.now(clock);
        if (year == 0) {
            year = today.getYear();
        }
        add(pageHead("Year in Pixels", "Setiap kotak adalah satu hari. Warnanya mengikuti suasana hatimu. Klik kotak untuk membuka jurnalnya."));

        Button prev = new Button(VaadinIcon.ANGLE_LEFT.create());
        prev.getElement().setAttribute("aria-label", "Tahun sebelumnya");
        prev.addClickListener(e -> {
            year--;
            reload();
        });
        Button next = new Button(VaadinIcon.ANGLE_RIGHT.create());
        next.getElement().setAttribute("aria-label", "Tahun berikutnya");
        next.setEnabled(year < today.getYear());
        next.addClickListener(e -> {
            year++;
            reload();
        });
        Span label = new Span(String.valueOf(year));
        label.addClassName("rk-year-label");
        Div nav = new Div(prev, label, next);
        nav.addClassName("rk-week-nav");
        add(nav);

        Map<LocalDate, PixelDay> pixels = insights.yearPixels(userId, year);

        Div grid = new Div();
        grid.addClassName("rk-pixels");
        grid.getElement().setAttribute("role", "grid");
        Div header = new Div(new Span(""));
        header.addClassNames("rk-pixel-row", "head");
        for (int d = 1; d <= 31; d++) {
            Span n = new Span(d % 5 == 0 || d == 1 ? String.valueOf(d) : "");
            n.addClassName("rk-pixel-num");
            header.add(n);
        }
        grid.add(header);
        for (int m = 1; m <= 12; m++) {
            Div row = new Div();
            row.addClassName("rk-pixel-row");
            Span name = new Span(MONTHS[m - 1]);
            name.addClassName("rk-pixel-month");
            row.add(name);
            int length = YearMonth.of(year, m).lengthOfMonth();
            for (int d = 1; d <= 31; d++) {
                Div cell = new Div();
                cell.addClassName("rk-pixel");
                if (d > length) {
                    cell.addClassName("void");
                    row.add(cell);
                    continue;
                }
                LocalDate date = LocalDate.of(year, m, d);
                PixelDay px = pixels.get(date);
                String title = DateFormatter.full(date);
                if (px != null) {
                    cell.addClassNames("filled", MoodPresenter.cssClass(px.mood()));
                    title += " · " + MoodPresenter.label(px.mood()) + " (" + String.format(Locale.ROOT, "%.1f", px.avgScore()) + "/5)";
                    cell.getElement().setAttribute("tabindex", "0");
                    cell.getElement().setAttribute("role", "button");
                    cell.addClickListener(e -> openDay(userId, date));
                    cell.getElement().addEventListener("keydown", e -> openDay(userId, date)).setFilter("event.key === 'Enter'");
                } else if (date.isAfter(today)) {
                    cell.addClassName("future");
                }
                cell.getElement().setAttribute("title", title);
                cell.getElement().setAttribute("aria-label", title);
                row.add(cell);
            }
            grid.add(row);
        }
        add(Widgets.card("Tahun " + year, pixels.size() + " hari tercatat", grid));

        Div legend = new Div();
        legend.addClassName("rk-pixel-legend");
        for (Mood m : Mood.values()) {
            Span swatch = new Span();
            swatch.addClassNames("rk-pixel", "filled", MoodPresenter.cssClass(m));
            Span text = new Span(MoodPresenter.label(m));
            legend.add(new Div(swatch, text));
        }
        legend.getStyle().set("margin-top", "14px");
        add(legend);
    }

    private void openDay(int userId, LocalDate date) {
        List<JournalEntry> list = journals.range(userId, date, date);
        if (list.size() == 1) {
            dialogs.openDetail(userId, list.get(0).getId(), this::reload, false);
            return;
        }
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(DateFormatter.full(date));
        Div stack = new Div();
        stack.addClassNames("rk-stack", "rk-dialog-body");
        list.forEach(e -> stack.add(EntryCard.create(e, () -> {
            dialog.close();
            dialogs.openDetail(userId, e.getId(), this::reload, false);
        })));
        dialog.add(stack);
        NativeButton close = new NativeButton("Tutup");
        close.addClickListener(e -> dialog.close());
        dialog.getFooter().add(close);
        dialog.open();
    }
}

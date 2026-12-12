package org.delcom.ifs25016springbootjournal.framework.view;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25016springbootjournal.adapter.presenter.DateFormatter;
import org.delcom.ifs25016springbootjournal.domain.entity.MoodSummary;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.framework.auth.AuthSession;
import org.delcom.ifs25016springbootjournal.framework.view.components.AbstractPage;
import org.delcom.ifs25016springbootjournal.framework.view.components.AsyncRunner;
import org.delcom.ifs25016springbootjournal.framework.view.components.JournalDialogs;
import org.delcom.ifs25016springbootjournal.framework.view.components.MoodTheme;
import org.delcom.ifs25016springbootjournal.framework.view.components.SummaryCard;
import org.delcom.ifs25016springbootjournal.framework.view.components.Toasts;
import org.delcom.ifs25016springbootjournal.framework.view.components.Widgets;
import org.delcom.ifs25016springbootjournal.usecase.JournalUseCase;
import org.delcom.ifs25016springbootjournal.usecase.WeeklySummaryUseCase;

import java.util.Optional;

import java.time.LocalDate;

@Route(value = "summary", layout = MainLayout.class)
@PageTitle("Ringkasan · RefleksiKu")
public class SummaryView extends AbstractPage {

    private final WeeklySummaryUseCase weekly;
    private final JournalUseCase journals;
    private final JournalDialogs dialogs;
    private final AsyncRunner runner;

    private LocalDate week;

    public SummaryView(AuthSession auth, WeeklySummaryUseCase weekly, JournalUseCase journals,
                       JournalDialogs dialogs, AsyncRunner runner) {
        super(auth);
        this.weekly = weekly;
        this.journals = journals;
        this.dialogs = dialogs;
        this.runner = runner;
    }

    @Override
    protected void render(User user) {
        int userId = user.getId();
        LocalDate current = weekly.currentWeekStart();
        if (week == null) {
            week = current;
        }
        LocalDate weekEnd = week.plusDays(6);

        add(pageHead("Ringkasan mingguan", "Gambaran emosionalmu selama satu minggu, disusun AI dari jurnalmu."));

        Button prev = new Button(VaadinIcon.ANGLE_LEFT.create());
        prev.getElement().setAttribute("aria-label", "Minggu sebelumnya");
        prev.addClickListener(e -> go(week.minusWeeks(1)));
        Button next = new Button(VaadinIcon.ANGLE_RIGHT.create());
        next.getElement().setAttribute("aria-label", "Minggu berikutnya");
        next.setEnabled(week.isBefore(current));
        next.addClickListener(e -> go(week.plusWeeks(1)));
        Button thisWeek = Widgets.tertiary("Minggu ini");
        thisWeek.setEnabled(!week.equals(current));
        thisWeek.addClickListener(e -> go(current));
        Span label = new Span(DateFormatter.weekRange(week));
        label.addClassName("rk-week-label");
        Div nav = new Div(prev, label, next, thisWeek);
        nav.addClassName("rk-week-nav");
        nav.getStyle().set("margin-bottom", "20px");
        add(nav);

        boolean hasEntries = !journals.range(userId, week, weekEnd).isEmpty();
        Optional<MoodSummary> existing = weekly.find(userId, week);

        Div loading = Widgets.loading("AI sedang merangkum minggu ini…");
        Button generate = Widgets.primary(existing.isPresent() ? "Buat ulang dengan AI" : "Buat ringkasan",
                VaadinIcon.MAGIC);
        generate.addClickListener(e -> {
            generate.setEnabled(false);
            loading.setVisible(true);
            runner.run(UI.getCurrent(), () -> weekly.generate(userId, week, existing.isPresent()),
                    s -> {
                        Toasts.success("Ringkasan mingguan siap.");
                        MoodTheme.refresh(journals, userId);
                        reload();
                    },
                    Toasts::error,
                    () -> {
                        loading.setVisible(false);
                        generate.setEnabled(true);
                    });
        });

        if (existing.isPresent()) {
            add(SummaryCard.create(existing.get()));
            Div actions = new Div(generate);
            actions.getStyle().set("margin-top", "16px");
            add(actions);
        } else if (hasEntries) {
            add(Widgets.emptyState(VaadinIcon.CHART_TIMELINE, "Ringkasan belum dibuat",
                    "Minggu ini ada jurnal. Minta AI merangkum suasana hatimu.", generate));
        } else {
            Button write = Widgets.primary("Tulis jurnal", VaadinIcon.PLUS);
            write.addClickListener(e -> dialogs.openEditor(userId, null, this::reload));
            add(Widgets.emptyState(VaadinIcon.BOOK, "Tidak ada jurnal pada minggu ini",
                    "Ringkasan dibuat dari jurnal yang kamu tulis pada minggu tersebut.", write));
        }
        add(loading);
    }

    private void go(LocalDate newWeek) {
        week = newWeek;
        reload();
    }
}

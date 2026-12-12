package org.delcom.ifs25016springbootjournal.framework.view;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25016springbootjournal.adapter.presenter.MoodPresenter;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.domain.model.ViewModels.DashboardData;
import org.delcom.ifs25016springbootjournal.framework.auth.AuthSession;
import org.delcom.ifs25016springbootjournal.framework.view.components.AbstractPage;
import org.delcom.ifs25016springbootjournal.framework.view.components.AsyncRunner;
import org.delcom.ifs25016springbootjournal.framework.view.components.EntryCard;
import org.delcom.ifs25016springbootjournal.framework.view.components.JournalDialogs;
import org.delcom.ifs25016springbootjournal.framework.view.components.MoodCharts;
import org.delcom.ifs25016springbootjournal.framework.view.components.MoodTheme;
import org.delcom.ifs25016springbootjournal.framework.view.components.SummaryCard;
import org.delcom.ifs25016springbootjournal.framework.view.components.Toasts;
import org.delcom.ifs25016springbootjournal.framework.view.components.Widgets;
import org.delcom.ifs25016springbootjournal.usecase.DashboardUseCase;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.StreakInfo;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.TrendReport;
import org.delcom.ifs25016springbootjournal.framework.view.components.StreakCard;
import org.delcom.ifs25016springbootjournal.framework.view.components.TrendChart;
import org.delcom.ifs25016springbootjournal.usecase.InsightsUseCase;
import org.delcom.ifs25016springbootjournal.usecase.JournalUseCase;
import org.delcom.ifs25016springbootjournal.usecase.WeeklySummaryUseCase;

import java.time.Clock;
import java.time.LocalDate;

@Route(value = "", layout = MainLayout.class)
@PageTitle("Beranda · RefleksiKu")
public class DashboardView extends AbstractPage {

    private final DashboardUseCase dashboard;
    private final WeeklySummaryUseCase weekly;
    private final JournalUseCase journals;
    private final InsightsUseCase insights;
    private final JournalDialogs dialogs;
    private final AsyncRunner runner;
    private final Clock clock;

    public DashboardView(AuthSession auth, DashboardUseCase dashboard, WeeklySummaryUseCase weekly,
                         JournalUseCase journals, InsightsUseCase insights, JournalDialogs dialogs,
                         AsyncRunner runner, Clock clock) {
        super(auth);
        this.dashboard = dashboard;
        this.weekly = weekly;
        this.journals = journals;
        this.insights = insights;
        this.dialogs = dialogs;
        this.runner = runner;
        this.clock = clock;
    }

    @Override
    protected void render(User user) {
        int userId = user.getId();
        DashboardData data = dashboard.load(userId);
        LocalDate today = LocalDate.now(clock);
        MoodTheme.apply(data.currentMood());

        Button write = Widgets.primary("Tulis jurnal", VaadinIcon.PLUS);
        write.addClickListener(e -> dialogs.openEditor(userId, null, this::reload));
        add(pageHead("Halo, " + user.firstName(), MoodPresenter.headline(data.currentMood()), write));

        StreakInfo streak = insights.streak(userId);
        if (!streak.wroteToday()) {
            add(reminderBanner(user, userId));
        }

        Div stats = new Div(
                Widgets.statCard(String.valueOf(data.totalEntries()), "Total jurnal"),
                Widgets.statCard(String.valueOf(data.entriesThisWeek()), "Jurnal minggu ini"),
                Widgets.statCard(data.streakDays() + " hari", "Menulis berturut-turut"),
                data.dominantMood() == null
                        ? Widgets.emptyStatCard("Mood dominan 30 hari")
                        : Widgets.moodStatCard(data.dominantMood(), "Mood dominan 30 hari"));
        stats.addClassName("rk-stats");
        add(stats);

        Div timeline;
        if (data.timeline().isEmpty()) {
            timeline = Widgets.card("Perubahan mood", "14 hari terakhir",
                    emptyHint("Grafik muncul setelah jurnalmu dianalisis."));
        } else {
            timeline = Widgets.card("Perubahan mood", "14 hari terakhir",
                    MoodCharts.timeline(data.timeline(), today, DashboardUseCase.TIMELINE_DAYS));
        }
        boolean noDistribution = data.distribution().values().stream().allMatch(c -> c == 0);
        Div distribution = Widgets.card("Statistik mood", "30 hari terakhir",
                noDistribution ? emptyHint("Belum ada mood yang tercatat bulan ini.")
                        : Widgets.moodBars(data.distribution()));
        Div grid = new Div(timeline, distribution);
        grid.addClassName("rk-grid-2");
        add(grid);

        add(streakAndTrend(userId, streak));
        add(summarySection(userId, today, data));
        add(recentSection(userId, data));
    }

    private Div reminderBanner(User user, int userId) {
        Span text = new Span(user.isReminderEnabled()
                ? "Kamu belum menulis hari ini. Pengingat aktif pukul " + user.getReminderTime() + "."
                : "Kamu belum menulis hari ini. Luangkan satu menit untuk bercerita.");
        Button write = Widgets.primary("Tulis sekarang", VaadinIcon.EDIT);
        write.addClickListener(e -> dialogs.openEditor(userId, null, this::reload));
        Button settings = Widgets.tertiary(user.isReminderEnabled() ? "Atur pengingat" : "Aktifkan pengingat", VaadinIcon.BELL);
        settings.addClickListener(e -> UI.getCurrent().navigate(ProfileView.class));
        Div banner = new Div(new Span("\uD83D\uDD14"), text, write, settings);
        banner.addClassName("rk-reminder");
        return banner;
    }

    private Div streakAndTrend(int userId, StreakInfo streak) {
        TrendReport t = insights.trend(userId, 7);
        Button more = Widgets.tertiary("Lihat semua wawasan", VaadinIcon.ARROW_RIGHT);
        more.addClickListener(e -> UI.getCurrent().navigate(InsightsView.class));
        Div trend = t.analyzedEntries() == 0
                ? Widgets.card("Tren 7 hari", "Skor suasana hati", emptyHint("Grafik muncul setelah ada jurnal yang dianalisis."))
                : Widgets.card("Tren 7 hari", "Skor suasana hati", TrendChart.create(t.points()), more);
        Div streakCard = Widgets.card("Streak menulis", streak.totalDays() + " hari pernah menulis",
                StreakCard.create(streak, false));
        Div grid = new Div(streakCard, trend);
        grid.addClassName("rk-grid-2");
        grid.getStyle().set("margin-top", "20px");
        return grid;
    }

    private Div summarySection(int userId, LocalDate today, DashboardData data) {
        Div loading = Widgets.loading("AI sedang merangkum minggumu…");
        Button generate = Widgets.primary(data.latestSummary() == null
                ? "Buat ringkasan minggu ini" : "Perbarui ringkasan minggu ini", VaadinIcon.MAGIC);
        generate.addClickListener(e -> {
            generate.setEnabled(false);
            loading.setVisible(true);
            runner.run(UI.getCurrent(), () -> weekly.generate(userId, today, false),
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

        Div box = new Div();
        box.addClassNames("rk-stack");
        box.getStyle().set("margin-top", "20px");
        if (data.latestSummary() == null) {
            box.add(Widgets.emptyState(VaadinIcon.CHART_TIMELINE, "Belum ada ringkasan mingguan",
                    "Tulis beberapa jurnal, lalu minta AI merangkum kondisi emosionalmu minggu ini.", generate));
        } else {
            Button all = Widgets.tertiary("Lihat semua ringkasan", VaadinIcon.ARROW_RIGHT);
            all.addClickListener(e -> UI.getCurrent().navigate(SummaryView.class));
            box.add(SummaryCard.create(data.latestSummary()), new Div(generate, all));
        }
        box.add(loading);
        return box;
    }

    private Div recentSection(int userId, DashboardData data) {
        Div list = new Div();
        list.addClassName("rk-stack");
        Div card;
        if (data.recent().isEmpty()) {
            Button first = Widgets.primary("Tulis jurnal pertamamu", VaadinIcon.PLUS);
            first.addClickListener(e -> dialogs.openEditor(userId, null, this::reload));
            card = Widgets.card("Jurnal terbaru", null, Widgets.emptyState(VaadinIcon.BOOK, "Belum ada jurnal",
                    "Mulai dengan beberapa kalimat tentang hari ini.", first));
        } else {
            data.recent().forEach(e -> list.add(EntryCard.create(e,
                    () -> dialogs.openDetail(userId, e.getId(), this::reload, false))));
            Button all = Widgets.tertiary("Semua jurnal", VaadinIcon.ARROW_RIGHT);
            all.addClickListener(e -> UI.getCurrent().navigate(JournalsView.class));
            card = Widgets.card("Jurnal terbaru", null, list, all);
        }
        card.getStyle().set("margin-top", "20px");
        return card;
    }

    private static Paragraph emptyHint(String text) {
        Paragraph p = new Paragraph(text);
        p.addClassName("rk-note");
        return p;
    }
}

package org.delcom.ifs25016springbootjournal.framework.view;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.HasElement;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.HighlightConditions;
import com.vaadin.flow.router.RouterLayout;
import com.vaadin.flow.router.RouterLink;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.framework.auth.AuthSession;
import org.delcom.ifs25016springbootjournal.framework.view.components.Brand;
import org.delcom.ifs25016springbootjournal.framework.view.components.Confirm;
import org.delcom.ifs25016springbootjournal.framework.view.components.MoodTheme;
import org.delcom.ifs25016springbootjournal.domain.model.Affirmations;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.StreakInfo;
import org.delcom.ifs25016springbootjournal.framework.view.components.BrowserActions;
import org.delcom.ifs25016springbootjournal.framework.view.components.JournalDialogs;
import org.delcom.ifs25016springbootjournal.framework.view.components.Widgets;
import org.delcom.ifs25016springbootjournal.framework.view.components.StreakCard;
import org.delcom.ifs25016springbootjournal.usecase.InsightsUseCase;
import org.delcom.ifs25016springbootjournal.usecase.JournalUseCase;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Kerangka aplikasi setelah login: sidebar (menjadi bar bawah di ponsel), bar atas untuk ponsel,
 * dan area isi. Tema warna mengikuti mood terbaru pengguna.
 */
public class MainLayout extends Div implements RouterLayout {

    private static final String ARIA_LABEL = "aria-label";
    private static final String LOGOUT = "Keluar";

    private final AuthSession auth;
    private final JournalUseCase journals;
    private final InsightsUseCase insights;
    private final JournalDialogs dialogs;
    private final Clock clock;

    private final Div nav = new Div();
    private final Div widgets = new Div();
    private final Div userBox = new Div();
    private final Div host = new Div();

    public MainLayout(AuthSession auth, JournalUseCase journals, InsightsUseCase insights, JournalDialogs dialogs,
                      Clock clock) {
        this.auth = auth;
        this.journals = journals;
        this.insights = insights;
        this.dialogs = dialogs;
        this.clock = clock;
        addClassName("rk-shell");

        Div sidebar = new Div();
        sidebar.addClassName("rk-sidebar");
        sidebar.getElement().setAttribute("role", "complementary");
        sidebar.getElement().setAttribute(ARIA_LABEL, "Panel samping");
        nav.addClassName("rk-nav");
        nav.getElement().setAttribute("role", "navigation");
        nav.getElement().setAttribute(ARIA_LABEL, "Menu utama");
        Div spacer = new Div();
        spacer.addClassName("rk-spacer");
        userBox.addClassName("rk-user");
        widgets.addClassName("rk-side-widgets");
        sidebar.add(Brand.row(), nav, widgets, spacer, userBox);

        Button mobileLogout = new Button(VaadinIcon.SIGN_OUT.create());
        mobileLogout.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        mobileLogout.getElement().setAttribute(ARIA_LABEL, LOGOUT);
        mobileLogout.addClickListener(e -> confirmLogout());
        Div topbar = new Div(Brand.row(), mobileLogout);
        topbar.addClassName("rk-topbar");
        topbar.getElement().setAttribute("role", "banner");
        host.getElement().setAttribute("role", "main");

        Div main = new Div(topbar, host);
        main.addClassName("rk-main");
        add(sidebar, main);

        ComponentUtil.setData(UI.getCurrent(), MainLayout.class, this);
    }

    /** Menyegarkan kartu pengguna di sidebar (dipanggil setelah profil berubah). */
    public static void refreshUser() {
        UI ui = UI.getCurrent();
        MainLayout layout = ui == null ? null : ComponentUtil.getData(ui, MainLayout.class);
        if (layout != null) {
            layout.renderUser();
        }
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        Widgets.preparePage(attachEvent.getUI());
        renderUser();
        auth.currentUser().ifPresent(u -> MoodTheme.refresh(journals, u.getId()));
    }

    @Override
    public void showRouterLayoutContent(HasElement content) {
        host.getElement().removeAllChildren();
        if (content != null) {
            host.getElement().appendChild(content.getElement());
        }
    }

    private void renderUser() {
        User user = auth.currentUser().orElse(null);
        nav.removeAll();
        userBox.removeAll();
        widgets.removeAll();
        if (user == null) {
            return;
        }
        nav.add(section("Menu"));
        nav.add(link("Beranda", VaadinIcon.HOME, DashboardView.class, true));
        nav.add(link("Jurnal", VaadinIcon.BOOK, JournalsView.class, false));
        nav.add(link("Ringkasan", VaadinIcon.CHART_TIMELINE, SummaryView.class, false));
        nav.add(section("Wawasan"));
        nav.add(link("Tren mood", VaadinIcon.CHART_LINE, InsightsView.class, false));
        nav.add(link("Year in Pixels", VaadinIcon.GRID_SMALL, PixelsView.class, false));
        nav.add(section("Kenyamanan"));
        nav.add(link("Kotak P3K", VaadinIcon.HEART, ComfortView.class, false));
        nav.add(link("Ekspor", VaadinIcon.DOWNLOAD, ExportView.class, false));
        nav.add(section("Akun"));
        nav.add(link("Profil", VaadinIcon.USER, ProfileView.class, false));
        if (user.isAdmin()) {
            nav.add(link("Pengguna", VaadinIcon.USERS, UsersView.class, false));
        }

        renderWidgets(user);

        Avatar avatar = new Avatar(user.getFullName());
        if (user.getPhotoPath() != null) {
            avatar.setImage(user.getPhotoPath());
        }
        Span name = new Span(user.getFullName());
        name.addClassName("rk-user-name");
        Span role = new Span(user.isAdmin() ? "Administrator" : "Pengguna");
        role.addClassName("rk-user-role");
        Div info = new Div(name, new Div(role));
        info.addClassName("rk-user-info");

        Button logout = new Button(VaadinIcon.SIGN_OUT.create());
        logout.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        logout.getElement().setAttribute(ARIA_LABEL, LOGOUT);
        logout.getElement().setAttribute("title", LOGOUT);
        logout.addClickListener(e -> confirmLogout());
        userBox.add(avatar, info, logout);
    }

    /** Pintasan menulis, streak, dan kalimat penyemangat harian agar sidebar terasa hidup. */
    private void renderWidgets(User user) {
        int userId = user.getId();
        Button write = new Button("Tulis jurnal", VaadinIcon.PLUS.create());
        write.addThemeName("primary");
        write.addClassName("rk-side-write");
        write.addClickListener(e -> dialogs.openEditor(userId, null, () -> UI.getCurrent().getPage().reload()));

        StreakInfo streak = insights.streak(userId);
        Div streakBox = StreakCard.create(streak, true);

        String today = Affirmations.forDay(LocalDate.now(clock), journals.latestMood(userId).orElse(null));
        Span quote = new Span("\u201C" + today + "\u201D");
        Div affirmation = new Div(new Span("Untukmu hari ini"), new Div(quote));
        affirmation.addClassName("rk-side-quote");

        widgets.add(write, streakBox, affirmation);
        BrowserActions.scheduleReminder(user.isReminderEnabled(), user.getReminderTime(), streak.wroteToday());
    }

    private static Span section(String text) {
        Span label = new Span(text);
        label.addClassName("rk-nav-section");
        return label;
    }

    private static RouterLink link(String text, VaadinIcon icon, Class<? extends com.vaadin.flow.component.Component> target,
                                   boolean exact) {
        RouterLink link = new RouterLink();
        link.setRoute(target);
        link.add(icon.create(), new Span(text));
        link.setHighlightCondition(exact ? HighlightConditions.sameLocation() : HighlightConditions.locationPrefix());
        return link;
    }

    private void confirmLogout() {
        Confirm.ask("Keluar dari RefleksiKu?", "Sesimu akan diakhiri dan kamu perlu masuk lagi.", LOGOUT, false,
                auth::logout);
    }
}
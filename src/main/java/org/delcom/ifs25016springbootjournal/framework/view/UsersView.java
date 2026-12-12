package org.delcom.ifs25016springbootjournal.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25016springbootjournal.adapter.presenter.DateFormatter;
import org.delcom.ifs25016springbootjournal.domain.entity.Role;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.domain.exception.DomainException;
import org.delcom.ifs25016springbootjournal.domain.model.ViewModels.UserOverview;
import org.delcom.ifs25016springbootjournal.framework.auth.AdminOnly;
import org.delcom.ifs25016springbootjournal.framework.auth.AuthSession;
import org.delcom.ifs25016springbootjournal.framework.view.components.AbstractPage;
import org.delcom.ifs25016springbootjournal.framework.view.components.Confirm;
import org.delcom.ifs25016springbootjournal.framework.view.components.Toasts;
import org.delcom.ifs25016springbootjournal.framework.view.components.Widgets;
import org.delcom.ifs25016springbootjournal.usecase.AdminUseCase;

import java.util.List;

/** Manajemen akun untuk ADMIN. Isi jurnal pengguna sengaja tidak ditampilkan di sini. */
@Route(value = "users", layout = MainLayout.class)
@PageTitle("Pengguna · RefleksiKu")
@AdminOnly
public class UsersView extends AbstractPage {

    private final AdminUseCase admin;

    public UsersView(AuthSession auth, AdminUseCase admin) {
        super(auth);
        this.admin = admin;
    }

    @Override
    protected void render(User actor) {
        add(pageHead("Pengguna", "Kelola akun dan peran. Isi jurnal pengguna bersifat pribadi dan tidak dapat dilihat admin."));

        List<UserOverview> users = admin.listUsers(actor);
        Grid<UserOverview> grid = new Grid<>();
        grid.setItems(users);
        grid.setAllRowsVisible(true);
        grid.addColumn(o -> o.user().getFullName()).setHeader("Nama").setAutoWidth(true).setFlexGrow(1);
        grid.addColumn(o -> o.user().getUsername()).setHeader("Username").setAutoWidth(true);
        grid.addComponentColumn(o -> {
            Span badge = new Span(o.user().isAdmin() ? "Admin" : "User");
            badge.getElement().getThemeList().add("badge " + (o.user().isAdmin() ? "success" : "contrast"));
            return badge;
        }).setHeader("Role").setAutoWidth(true);
        grid.addColumn(UserOverview::entryCount).setHeader("Jurnal").setAutoWidth(true);
        grid.addComponentColumn(o -> o.dominantMood() == null
                ? new Span("–") : Widgets.moodChip(o.dominantMood(), false)).setHeader("Mood dominan").setAutoWidth(true);
        grid.addColumn(o -> DateFormatter.dayMonthYear(o.user().getCreatedAt().toLocalDate()))
                .setHeader("Bergabung").setAutoWidth(true);
        grid.addComponentColumn(o -> actions(actor, o)).setHeader("Aksi").setAutoWidth(true);

        Div card = new Div(grid);
        card.addClassName("rk-card");
        add(card);
    }

    private Div actions(User actor, UserOverview o) {
        User target = o.user();
        Div box = new Div();
        box.getStyle().set("display", "flex").set("gap", "4px").set("flex-wrap", "wrap");
        if (target.getId().equals(actor.getId())) {
            Span self = new Span("Akun kamu");
            self.addClassName("rk-note");
            box.add(self);
            return box;
        }
        Role newRole = target.isAdmin() ? Role.USER : Role.ADMIN;
        Button change = Widgets.tertiary(target.isAdmin() ? "Jadikan User" : "Jadikan Admin", VaadinIcon.KEY);
        change.addClickListener(e -> Confirm.ask("Ubah role " + target.getUsername() + "?",
                "Role akan menjadi " + newRole.name() + ".", "Ubah role", false, () -> {
                    try {
                        admin.changeRole(actor, target.getId(), newRole);
                        Toasts.success("Role " + target.getUsername() + " diubah.");
                        reload();
                    } catch (DomainException ex) {
                        Toasts.error(ex.getMessage());
                    }
                }));
        Button delete = Widgets.danger("Hapus", VaadinIcon.TRASH);
        delete.addClickListener(e -> Confirm.ask("Hapus akun " + target.getUsername() + "?",
                "Akun beserta seluruh jurnal dan ringkasannya (" + o.entryCount() + " jurnal) dihapus permanen.",
                "Hapus akun", true, () -> {
                    try {
                        admin.deleteUser(actor, target.getId());
                        Toasts.success("Akun " + target.getUsername() + " dihapus.");
                        reload();
                    } catch (DomainException ex) {
                        Toasts.error(ex.getMessage());
                    }
                }));
        box.add(change, delete);
        return box;
    }
}

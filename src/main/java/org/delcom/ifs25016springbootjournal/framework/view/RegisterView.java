package org.delcom.ifs25016springbootjournal.framework.view;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.NativeButton;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25016springbootjournal.framework.auth.AuthSession;
import org.delcom.ifs25016springbootjournal.framework.auth.PublicView;
import org.delcom.ifs25016springbootjournal.framework.view.components.AsyncRunner;
import org.delcom.ifs25016springbootjournal.framework.view.components.AuthLayout;
import org.delcom.ifs25016springbootjournal.framework.view.components.NativeField;
import org.delcom.ifs25016springbootjournal.framework.view.components.Toasts;
import org.delcom.ifs25016springbootjournal.framework.view.components.Widgets;
import org.delcom.ifs25016springbootjournal.usecase.AuthUseCase;

@Route("register")
@PageTitle("Daftar · RefleksiKu")
@PublicView
public class RegisterView extends Div {

    private final AuthUseCase authUseCase;
    private final AuthSession session;
    private final AsyncRunner runner;

    private final NativeField fullName = new NativeField("register-fullname", "Nama lengkap", "text", "name");
    private final NativeField username = new NativeField("register-username", "Username", "text", "username");
    private final NativeField password = new NativeField("register-password", "Password (minimal 8 karakter)", "password", "new-password");
    private final NativeField confirm = new NativeField("register-confirm", "Ulangi password", "password", "new-password");
    private final Div error = new Div();
    private final NativeButton submit = new NativeButton("Buat akun");
    private final Div loading = Widgets.loading("Membuat akunmu…");

    public RegisterView(AuthUseCase authUseCase, AuthSession session, AsyncRunner runner) {
        this.authUseCase = authUseCase;
        this.session = session;
        this.runner = runner;

        error.addClassName("rk-auth-error");
        error.getElement().setAttribute("role", "alert");
        error.setVisible(false);

        submit.setId("register-submit");
        submit.addClassNames("rk-btn", "rk-btn-primary");
        submit.getElement().setAttribute("type", "submit");
        submit.addClickListener(e -> submit());
        submit.addClickShortcut(Key.ENTER);

        Paragraph alt = new Paragraph("Sudah punya akun? ");
        alt.add(new Anchor("login", "Masuk"));
        alt.addClassName("rk-auth-alt");

        add(AuthLayout.build("Buat akun baru", "Mulai mencatat dan mengenali suasana hatimu.",
                error, fullName, username, password, confirm, submit, loading, alt));
        setSizeFull();
    }

    private void submit() {
        fullName.clearError();
        username.clearError();
        password.clearError();
        confirm.clearError();
        error.setVisible(false);

        String name = fullName.getValue().trim();
        String user = username.getValue().trim();
        String pass = password.getValue();
        boolean valid = true;
        if (name.length() < 2) {
            fullName.setError("Nama lengkap wajib diisi (minimal 2 karakter).");
            valid = false;
        }
        if (user.isEmpty()) {
            username.setError("Username wajib diisi.");
            valid = false;
        }
        if (pass.length() < 8) {
            password.setError("Password minimal 8 karakter.");
            valid = false;
        }
        if (!pass.equals(confirm.getValue())) {
            confirm.setError("Konfirmasi password tidak sama.");
            valid = false;
        }
        if (!valid) {
            return;
        }

        submit.setEnabled(false);
        loading.setVisible(true);
        UI ui = UI.getCurrent();
        runner.run(ui, () -> authUseCase.register(user, name, pass),
                u -> {
                    session.login(u);
                    Toasts.success("Akun dibuat. Selamat datang, " + u.firstName() + "!");
                    ui.navigate("");
                },
                message -> {
                    error.setText(message);
                    error.setVisible(true);
                },
                () -> {
                    loading.setVisible(false);
                    submit.setEnabled(true);
                });
    }
}

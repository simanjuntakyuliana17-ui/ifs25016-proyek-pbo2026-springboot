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
import org.delcom.ifs25016springbootjournal.framework.view.components.Widgets;
import org.delcom.ifs25016springbootjournal.usecase.AuthUseCase;

@Route("login")
@PageTitle("Masuk · RefleksiKu")
@PublicView
public class LoginView extends Div {

    private final AuthUseCase authUseCase;
    private final AuthSession session;
    private final AsyncRunner runner;

    private final NativeField username = new NativeField("login-username", "Username", "text", "username");
    private final NativeField password = new NativeField("login-password", "Password", "password", "current-password");
    private final Div error = new Div();
    private final NativeButton submit = new NativeButton("Masuk");
    private final Div loading = Widgets.loading("Memeriksa akunmu…");

    public LoginView(AuthUseCase authUseCase, AuthSession session, AsyncRunner runner) {
        this.authUseCase = authUseCase;
        this.session = session;
        this.runner = runner;

        error.addClassName("rk-auth-error");
        error.getElement().setAttribute("role", "alert");
        error.setVisible(false);

        submit.setId("login-submit");
        submit.addClassNames("rk-btn", "rk-btn-primary");
        submit.getElement().setAttribute("type", "submit");
        submit.addClickListener(e -> submit());
        submit.addClickShortcut(Key.ENTER);

        Anchor register = new Anchor("register", "Daftar sekarang");
        Paragraph alt = new Paragraph("Belum punya akun? ");
        alt.add(register);
        alt.addClassName("rk-auth-alt");

        add(AuthLayout.build("Selamat datang kembali", "Masuk untuk melanjutkan jurnalmu.",
                error, username, password, submit, loading, alt));
        setSizeFull();
    }

    private void submit() {
        username.clearError();
        password.clearError();
        error.setVisible(false);

        String user = username.getValue().trim();
        String pass = password.getValue();
        boolean valid = true;
        if (user.isEmpty()) {
            username.setError("Username wajib diisi.");
            valid = false;
        }
        if (pass.isEmpty()) {
            password.setError("Password wajib diisi.");
            valid = false;
        }
        if (!valid) {
            return;
        }

        submit.setEnabled(false);
        loading.setVisible(true);
        UI ui = UI.getCurrent();
        runner.run(ui, () -> authUseCase.login(user, pass),
                u -> {
                    session.login(u);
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

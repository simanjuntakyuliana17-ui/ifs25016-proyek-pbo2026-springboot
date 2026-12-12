package org.delcom.ifs25016springbootjournal.framework.auth;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.server.VaadinSession;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.domain.exception.EntityNotFoundException;
import org.delcom.ifs25016springbootjournal.usecase.AuthUseCase;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Status login per sesi browser. Yang disimpan di sesi hanya id pengguna; data akun (termasuk
 * role) selalu dibaca ulang dari database, sehingga perubahan role atau penghapusan akun oleh
 * admin langsung berlaku pada navigasi berikutnya.
 */
@Component
public class AuthSession {

    private static final String USER_ID = "auth.userId";

    private final AuthUseCase auth;

    public AuthSession(AuthUseCase auth) {
        this.auth = auth;
    }

    public void login(User user) {
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null) {
            session.setAttribute(USER_ID, user.getId());
        }
    }

    /** Pengguna yang sedang login; kosong bila belum login atau akunnya sudah dihapus. */
    public Optional<User> currentUser() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session == null) {
            return Optional.empty();
        }
        Object id = session.getAttribute(USER_ID);
        if (!(id instanceof Integer userId)) {
            return Optional.empty();
        }
        try {
            return Optional.of(auth.requireUser(userId));
        } catch (EntityNotFoundException e) {
            session.setAttribute(USER_ID, null);
            return Optional.empty();
        }
    }

    public boolean isLoggedIn() {
        return currentUser().isPresent();
    }

    /** Mengakhiri sesi dan membawa browser ke halaman login. */
    public void logout() {
        UI ui = UI.getCurrent();
        VaadinSession session = VaadinSession.getCurrent();
        if (ui != null) {
            ui.getPage().setLocation("login");
        }
        if (session != null && session.getSession() != null) {
            session.getSession().invalidate();
        }
    }
}

package org.delcom.ifs25016springbootjournal.framework.auth;

import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Penjaga rute (dipasang ke setiap UI baru):
 * belum login -> /login; sudah login membuka login/register -> beranda;
 * USER membuka halaman {@link AdminOnly} -> beranda.
 */
@Component
public class RouteGuard implements VaadinServiceInitListener {

    private final AuthSession session;

    public RouteGuard(AuthSession session) {
        this.session = session;
    }

    @Override
    public void serviceInit(ServiceInitEvent event) {
        event.getSource().addUIInitListener(uiEvent ->
                uiEvent.getUI().addBeforeEnterListener(this::check));
    }

    private void check(BeforeEnterEvent event) {
        Class<?> target = event.getNavigationTarget();
        Optional<User> user = session.currentUser();

        if (target.isAnnotationPresent(PublicView.class)) {
            if (user.isPresent()) {
                event.forwardTo("");
            }
            return;
        }
        if (user.isEmpty()) {
            event.forwardTo("login");
            return;
        }
        if (target.isAnnotationPresent(AdminOnly.class) && !user.get().isAdmin()) {
            event.forwardTo("");
        }
    }
}

package org.delcom.ifs25016springbootjournal.framework.view.components;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.framework.auth.AuthSession;

/**
 * Dasar semua halaman di dalam shell. Vaadin membuat view sebelum penjaga rute berjalan, jadi isi
 * halaman baru dirender saat view terpasang ({@code onAttach}) dan pengguna sudah pasti login.
 */
public abstract class AbstractPage extends Div {

    protected final AuthSession auth;

    protected AbstractPage(AuthSession auth) {
        this.auth = auth;
        addClassName("rk-page");
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        reload();
    }

    /** Membangun ulang seluruh isi halaman dari data terbaru. */
    protected final void reload() {
        auth.currentUser().ifPresent(user -> {
            removeAll();
            render(user);
        });
    }

    protected abstract void render(User user);

    protected static Div pageHead(String title, String subtitle, Component... actions) {
        H1 h1 = new H1(title);
        h1.addClassName("rk-title");
        Div text = new Div(h1);
        if (subtitle != null && !subtitle.isBlank()) {
            Paragraph sub = new Paragraph(subtitle);
            sub.addClassName("rk-sub");
            text.add(sub);
        }
        Div head = new Div(text);
        head.addClassName("rk-page-head");
        if (actions.length > 0) {
            Div box = new Div(actions);
            box.addClassName("rk-actions");
            head.add(box);
        }
        return head;
    }
}

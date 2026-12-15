package org.delcom.ifs25016springbootjournal.framework.view.components;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import org.delcom.ifs25016springbootjournal.adapter.presenter.MoodPresenter;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;

/** Kerangka halaman masuk/daftar: panel hero berwarna di kiri, formulir di kanan. */
public final class AuthLayout {

    private AuthLayout() {
    }

    public static Div build(String heading, String subtitle, Component... formParts) {
        Div hero = new Div();
        hero.addClassName("rk-hero");
        H1 headline = new H1("Tulis hari ini, kenali dirimu");
        Div points = new Div(
                new Span("Catat apa yang kamu alami dan rasakan setiap hari."),
                new Span("AI membaca suasana hatimu dan menyusun ringkasan mingguan."),
                new Span("Dapatkan refleksi singkat, bukan diagnosis, untuk melangkah lebih ringan."));
        points.addClassName("rk-hero-points");
        Div moods = new Div();
        moods.addClassName("rk-hero-moods");
        for (Mood m : Mood.values()) {
            moods.add(new Span(MoodPresenter.emoji(m) + " " + MoodPresenter.label(m)));
        }
        Div spacer = new Div();
        spacer.addClassName("rk-spacer");
        hero.add(Brand.row(), headline, points, spacer, moods);

        Div card = new Div();
        card.addClassName("rk-auth-card");
        Paragraph sub = new Paragraph(subtitle);
        sub.addClassName("rk-sub");
        card.add(new H2(heading), sub);
        card.add(formParts);

        Div panel = new Div(card);
        panel.addClassName("rk-auth-panel");

        Div root = new Div(hero, panel);
        root.addClassName("rk-auth");
        root.getElement().setAttribute("role", "main");
        root.addAttachListener(e -> Widgets.preparePage(e.getUI()));
        return root;
    }
}

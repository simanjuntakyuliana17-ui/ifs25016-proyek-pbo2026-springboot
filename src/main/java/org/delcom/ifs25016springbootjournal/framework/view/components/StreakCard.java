package org.delcom.ifs25016springbootjournal.framework.view.components;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.StreakInfo;

/** Kartu streak: api, jumlah hari berturut-turut, dan titik tujuh hari terakhir. */
public final class StreakCard {

    @SuppressWarnings("unused")
    private static final String[] DAYS = {"S", "S", "R", "K", "J", "S", "M"};

    private StreakCard() {
    }

    /** @param compact true untuk versi kecil di sidebar */
    public static Div create(StreakInfo s, boolean compact) {
        Div card = new Div();
        card.addClassName("rk-streak");
        if (compact) {
            card.addClassName("compact");
        }
        Span flame = new Span(s.current() > 0 ? "🔥" : "🌱");
        flame.addClassName("rk-streak-flame");
        flame.getElement().setAttribute("aria-hidden", "true");
        Span count = new Span(s.current() + " hari");
        count.addClassName("rk-streak-count");
        String hint;
        if (s.current() == 0) {
            hint = "Tulis hari ini untuk memulai streak.";
        } else if (s.wroteToday()) {
            hint = "Hari ini sudah ditulis. Rekor: " + s.longest() + " hari.";
        } else {
            hint = "Tulis hari ini agar streak tidak putus.";
        }
        Div text = new Div(count, new Div(new Span(hint)));
        text.addClassName("rk-streak-text");
        card.add(flame, text);

        Div dots = new Div();
        dots.addClassName("rk-streak-dots");
        for (int i = 0; i < s.last7().size(); i++) {
            Span dot = new Span();
            dot.addClassName("rk-dot");
            boolean on = s.last7().get(i);
            if (on) {
                dot.addClassName("on");
            }
            dot.getElement().setAttribute("title", on ? "Menulis" : "Belum menulis");
            dots.add(dot);
        }
        card.add(dots);
        return card;
    }
}

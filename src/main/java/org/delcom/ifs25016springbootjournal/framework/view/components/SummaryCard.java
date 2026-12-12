package org.delcom.ifs25016springbootjournal.framework.view.components;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.ListItem;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.html.UnorderedList;
import org.delcom.ifs25016springbootjournal.adapter.presenter.DateFormatter;
import org.delcom.ifs25016springbootjournal.adapter.presenter.MoodPresenter;
import org.delcom.ifs25016springbootjournal.domain.entity.MoodSummary;

/** Kartu ringkasan emosional satu minggu, dipakai di dashboard dan halaman Ringkasan. */
public final class SummaryCard {

    private SummaryCard() {
    }

    public static Div create(MoodSummary s) {
        Div card = new Div();
        card.addClassNames("rk-card", "rk-week", "rk-stack", MoodPresenter.cssClass(s.getDominantMood()));

        Span range = new Span("Minggu " + DateFormatter.weekRange(s.getWeekStart()));
        range.addClassName("rk-card-title");
        Span count = new Span(s.getEntryCount() + " jurnal · dibuat " + DateFormatter.dateTime(s.getCreatedAt()));
        count.addClassName("rk-card-sub");
        Div titles = new Div(range, new Div(count));
        Div head = new Div(titles, Widgets.moodChip(s.getDominantMood(), true));
        head.addClassName("rk-card-head");
        card.add(head);

        Paragraph text = new Paragraph(s.getSummary());
        text.addClassName("rk-week-text");
        card.add(text);

        card.add(Widgets.moodBars(s.countsMap()));

        if (!s.highlightList().isEmpty()) {
            UnorderedList list = new UnorderedList();
            list.addClassName("rk-list");
            s.highlightList().forEach(h -> list.add(new ListItem(h)));
            card.add(new H4("Sorotan minggu ini"), list);
        }
        if (s.getAdvice() != null && !s.getAdvice().isBlank()) {
            Paragraph advice = new Paragraph(s.getAdvice());
            advice.addClassName("rk-week-text");
            card.add(new H4("Saran untuk minggu depan"), advice);
        }
        Paragraph note = new Paragraph("Ringkasan ini dibuat AI dari jurnalmu sebagai bahan refleksi, bukan diagnosis medis.");
        note.addClassName("rk-note");
        card.add(note);
        return card;
    }
}

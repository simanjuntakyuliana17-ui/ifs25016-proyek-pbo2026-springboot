package org.delcom.ifs25016springbootjournal.framework.view.components;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import org.delcom.ifs25016springbootjournal.adapter.presenter.DateFormatter;
import org.delcom.ifs25016springbootjournal.adapter.presenter.MoodPresenter;
import org.delcom.ifs25016springbootjournal.adapter.presenter.TextUtils;
import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;

/** Satu baris jurnal pada daftar. Bisa diklik atau dibuka dengan Enter. */
public final class EntryCard {

    private EntryCard() {
    }

    public static Div create(JournalEntry entry, Runnable onOpen) {
        Div card = new Div();
        card.addClassName("rk-entry");
        if (entry.isAnalyzed()) {
            card.addClassName(MoodPresenter.cssClass(entry.getMood()));
        }
        card.getElement().setAttribute("role", "button");
        card.getElement().setAttribute("tabindex", "0");
        card.getElement().setAttribute("aria-label", "Buka jurnal " + entry.getTitle());

        Div title = new Div(new Span(entry.getTitle()));
        title.addClassName("rk-entry-title");
        int words = TextUtils.wordCount(entry.getContent());
        Div meta = new Div(new Span(DateFormatter.full(entry.getEntryDate()) + " · " + words + " kata"));
        meta.addClassName("rk-entry-meta");
        Div left = new Div(title, meta);

        Div side = new Div();
        side.addClassName("rk-entry-side");
        if (entry.isAnalyzed()) {
            side.add(Widgets.moodChip(entry.getMood(), false));
        } else {
            Span pending = new Span("Belum dianalisis");
            pending.addClassName("rk-pending");
            side.add(pending);
        }

        Div excerpt = new Div(new Span(TextUtils.excerpt(entry.getContent(), 220)));
        excerpt.addClassName("rk-entry-excerpt");

        card.add(left, side, excerpt);
        Div chips = new Div();
        chips.addClassName("rk-meta-chips");
        if (entry.getCategory() != null) {
            Span c = new Span(entry.getCategory().emoji() + " " + entry.getCategory().label());
            c.addClassNames("rk-pill", "category");
            chips.add(c);
        }
        entry.tagList().stream().limit(3).forEach(t -> {
            Span tag = new Span("#" + t);
            tag.addClassNames("rk-pill", "tag");
            chips.add(tag);
        });
        entry.allTriggers().stream().limit(2).forEach(t -> {
            Span trig = new Span("\u26A1 " + t);
            trig.addClassNames("rk-pill", "trigger");
            chips.add(trig);
        });
        if (chips.getChildren().findAny().isPresent()) {
            card.add(chips);
        }
        card.addClickListener(e -> onOpen.run());
        card.getElement().addEventListener("keydown", e -> onOpen.run()).setFilter("event.key === 'Enter'");
        return card;
    }
}

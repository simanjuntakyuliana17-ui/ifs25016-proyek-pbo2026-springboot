package org.delcom.ifs25016springbootjournal.framework.view;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.ListItem;
import com.vaadin.flow.component.html.NativeButton;
import com.vaadin.flow.component.html.OrderedList;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25016springbootjournal.adapter.presenter.MoodPresenter;
import org.delcom.ifs25016springbootjournal.domain.entity.ComfortItem;
import org.delcom.ifs25016springbootjournal.domain.entity.ComfortKind;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.domain.exception.DomainException;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.ComfortNote;
import org.delcom.ifs25016springbootjournal.framework.auth.AuthSession;
import org.delcom.ifs25016springbootjournal.framework.view.components.AbstractPage;
import org.delcom.ifs25016springbootjournal.framework.view.components.AsyncRunner;
import org.delcom.ifs25016springbootjournal.framework.view.components.Confirm;
import org.delcom.ifs25016springbootjournal.framework.view.components.Toasts;
import org.delcom.ifs25016springbootjournal.framework.view.components.Widgets;
import org.delcom.ifs25016springbootjournal.usecase.ComfortBoxUseCase;
import org.delcom.ifs25016springbootjournal.usecase.ComfortBoxUseCase.Technique;
import org.delcom.ifs25016springbootjournal.usecase.JournalUseCase;

import java.util.List;

/** Kotak P3K Emosional: pertolongan pertama saat suasana hati berat, ditambah koleksi penenang pribadi. */
@Route(value = "comfort", layout = MainLayout.class)
@PageTitle("Kotak P3K · RefleksiKu")
public class ComfortView extends AbstractPage {

    private final ComfortBoxUseCase comfort;
    private final JournalUseCase journals;
    private final AsyncRunner runner;

    private Mood feeling;
    private String situation = "";

    public ComfortView(AuthSession auth, ComfortBoxUseCase comfort, JournalUseCase journals, AsyncRunner runner) {
        super(auth);
        this.comfort = comfort;
        this.journals = journals;
        this.runner = runner;
    }

    @Override
    protected void render(User user) {
        int userId = user.getId();
        if (feeling == null) {
            feeling = journals.latestMood(userId).orElse(Mood.ANXIOUS);
        }
        add(pageHead("Kotak P3K Emosional", "Pertolongan pertama untuk hari yang berat, dan tempat menyimpan hal-hal yang menenangkanmu."));
        add(firstAid(userId));
        add(boxCard(userId));
    }

    private Div firstAid(int userId) {
        Div moods = new Div();
        moods.addClassName("rk-filter");
        moods.getElement().setAttribute("role", "group");
        moods.getElement().setAttribute("aria-label", "Perasaanmu saat ini");
        for (Mood m : Mood.values()) {
            NativeButton b = new NativeButton(MoodPresenter.emoji(m) + " " + MoodPresenter.label(m));
            b.addClassName(MoodPresenter.cssClass(m));
            if (m == feeling) {
                b.getElement().setAttribute("selected", "");
            }
            b.getElement().setAttribute("aria-pressed", String.valueOf(m == feeling));
            b.addClickListener(e -> {
                feeling = m;
                reload();
            });
            moods.add(b);
        }

        TextArea story = new TextArea("Ada yang ingin kamu ceritakan? (opsional)");
        story.setMaxLength(500);
        story.setValue(situation);
        story.setWidthFull();
        story.setMinHeight("90px");
        story.addValueChangeListener(e -> situation = e.getValue());

        Div noteHost = new Div();
        Div loading = Widgets.loading("AI sedang menulis pesan untukmu…");
        Button ask = Widgets.primary("Beri aku P3K sekarang", VaadinIcon.HEART);
        ask.addClickListener(e -> {
            ask.setEnabled(false);
            loading.setVisible(true);
            noteHost.removeAll();
            runner.run(UI.getCurrent(), () -> comfort.comfortNote(userId, feeling, situation),
                    note -> noteHost.add(noteCard(note)), Toasts::error,
                    () -> {
                        loading.setVisible(false);
                        ask.setEnabled(true);
                    });
        });

        Div breathing = new Div(new Span("Tarik"), new Span("Tahan"), new Span("Hembus"), new Span("Tahan"));
        breathing.addClassName("rk-breath-labels");
        Div orb = new Div();
        orb.addClassName("rk-breath-orb");
        Div breath = new Div(orb, breathing);
        breath.addClassName("rk-breath");
        Paragraph breathHint = new Paragraph("Ikuti lingkaran: tarik napas saat membesar, hembuskan saat mengecil. Ulangi lima kali.");
        breathHint.addClassName("rk-note");

        Div techniques = new Div();
        techniques.addClassName("rk-technique-grid");
        for (Technique t : comfort.techniques(feeling)) {
            OrderedList steps = new OrderedList();
            steps.addClassName("rk-list");
            t.steps().forEach(s -> steps.add(new ListItem(s)));
            Div card = new Div(new H2(t.title()), new Paragraph(t.description()), steps);
            card.addClassName("rk-technique");
            techniques.add(card);
        }

        Div picks = new Div();
        picks.addClassName("rk-stack");
        List<ComfortItem> mine = comfort.forMood(userId, feeling);
        mine.stream().limit(3).forEach(i -> picks.add(itemCard(userId, i)));
        Div mineBox = new Div();
        if (!mine.isEmpty()) {
            mineBox.add(Widgets.subheading("Dari kotakmu sendiri"), picks);
        }

        Div body = new Div(moods, story, ask, loading, noteHost, breath, breathHint,
                Widgets.subheading("Teknik cepat untuk " + MoodPresenter.label(feeling).toLowerCase()), techniques, mineBox);
        body.addClassName("rk-stack");
        return Widgets.card("Aku butuh P3K sekarang", "Pilih perasaanmu, lalu ikuti langkah yang paling terasa cocok.", body);
    }

    private static Div noteCard(ComfortNote note) {
        Div box = new Div(new Paragraph(note.message()));
        box.addClassName("rk-comfort-note");
        if (!note.actions().isEmpty()) {
            OrderedList list = new OrderedList();
            list.addClassName("rk-list");
            note.actions().forEach(a -> list.add(new ListItem(a)));
            box.add(list);
        }
        return box;
    }

    private Div boxCard(int userId) {
        Select<ComfortKind> kind = new Select<>();
        kind.setLabel("Jenis");
        kind.setItems(ComfortKind.values());
        kind.setItemLabelGenerator(k -> k == null ? "" : k.emoji() + " " + k.label());
        kind.setValue(ComfortKind.QUOTE);

        TextField title = new TextField("Judul");
        title.setMaxLength(ComfortBoxUseCase.MAX_TITLE);
        title.setPlaceholder("mis. Kata ibu, Lagu favorit, Pantai kemarin");
        title.setWidthFull();
        TextArea content = new TextArea("Isi (opsional)");
        content.setMaxLength(ComfortBoxUseCase.MAX_CONTENT);
        content.setWidthFull();
        Select<Mood> forMood = new Select<>();
        forMood.setLabel("Paling berguna saat");
        forMood.setItems(Mood.values());
        // Pilihan kosong bernilai null, jadi harus ditangani di sini
        forMood.setItemLabelGenerator(m -> m == null
                ? "Kapan saja"
                : MoodPresenter.emoji(m) + " " + MoodPresenter.label(m));
        forMood.setEmptySelectionAllowed(true);
        forMood.setEmptySelectionCaption("Kapan saja");

        Button add = Widgets.primary("Simpan ke kotak", VaadinIcon.PLUS);
        add.addClickListener(e -> {
            title.setInvalid(false);
            try {
                comfort.add(userId, kind.getValue(), title.getValue(), content.getValue(), forMood.getValue());
                Toasts.success("Tersimpan di Kotak P3K.");
                reload();
            } catch (DomainException ex) {
                title.setInvalid(true);
                title.setErrorMessage(ex.getMessage());
            }
        });
        Div form = new Div(kind, title, content, forMood, add);
        form.addClassName("rk-form");

        Div list = new Div();
        list.addClassName("rk-stack");
        List<ComfortItem> items = comfort.list(userId);
        if (items.isEmpty()) {
            list.add(Widgets.emptyState(VaadinIcon.HEART, "Kotakmu masih kosong",
                    "Simpan kalimat, kenangan, lagu, atau orang yang membuatmu merasa lebih baik. Kamu juga bisa menyimpan jurnal bahagia dari halaman jurnal.",
                    null));
        } else {
            items.forEach(i -> list.add(itemCard(userId, i)));
        }
        Div grid = new Div(Widgets.card("Tambah isi kotak", null, form),
                Widgets.card("Isi kotakmu", items.size() + " item", list));
        grid.addClassName("rk-grid-2");
        grid.getStyle().set("margin-top", "20px");
        return grid;
    }

    private Div itemCard(int userId, ComfortItem i) {
        Span kindLabel = new Span(i.getKind().emoji() + " " + i.getKind().label()
                + (i.getForMood() == null ? "" : " · untuk " + MoodPresenter.label(i.getForMood()).toLowerCase()));
        kindLabel.addClassName("rk-comfort-kind");
        Span title = new Span(i.getTitle());
        title.addClassName("rk-comfort-title");
        Div card = new Div(kindLabel, new Div(title));
        card.addClassName("rk-comfort-item");
        if (i.getContent() != null && !i.getContent().isBlank()) {
            Div c = new Div(new Span(i.getContent()));
            c.addClassName("rk-comfort-content");
            card.add(c);
        }
        Button del = Widgets.danger("Hapus", VaadinIcon.TRASH);
        del.addClickListener(e -> Confirm.ask("Hapus item ini?", "\"" + i.getTitle() + "\" akan dihapus dari kotakmu.",
                "Hapus", true, () -> {
                    try {
                        comfort.delete(userId, i.getId());
                        Toasts.success("Item dihapus.");
                        reload();
                    } catch (DomainException ex) {
                        Toasts.error(ex.getMessage());
                    }
                }));
        card.add(del);
        return card;
    }
}
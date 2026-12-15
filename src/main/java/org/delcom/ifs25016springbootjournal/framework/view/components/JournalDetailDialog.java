package org.delcom.ifs25016springbootjournal.framework.view.components;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.ListItem;
import com.vaadin.flow.component.html.OrderedList;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import org.delcom.ifs25016springbootjournal.adapter.presenter.DateFormatter;
import org.delcom.ifs25016springbootjournal.adapter.presenter.MoodPresenter;
import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.exception.DomainException;
import org.delcom.ifs25016springbootjournal.usecase.ComfortBoxUseCase;
import org.delcom.ifs25016springbootjournal.usecase.JournalUseCase;

import java.util.function.Supplier;

/**
 * Isi lengkap satu jurnal beserta hasil AI-nya. Analisis dan refleksi yang sudah tersimpan
 * langsung tampil; bila belum ada, pengguna memintanya lewat tombol (dengan loading indicator).
 */
@SuppressWarnings("unused")
public class JournalDetailDialog extends Dialog {

    private final JournalUseCase journals;
    private final AsyncRunner runner;
    private final JournalDialogs dialogs;
    private final ComfortBoxUseCase comfort;
    private final int userId;
    private final Runnable onChanged;

    private JournalEntry entry;
    private boolean busy;

    private final Div body = new Div();
    private final Div loadingHost = new Div();

    public JournalDetailDialog(JournalUseCase journals, ComfortBoxUseCase comfort, AsyncRunner runner,
                               JournalDialogs dialogs, int userId, JournalEntry entry, Runnable onChanged) {
        this.journals = journals;
        this.comfort = comfort;
        this.runner = runner;
        this.dialogs = dialogs;
        this.userId = userId;
        this.entry = entry;
        this.onChanged = onChanged;

        body.addClassName("rk-dialog-body");
        add(body, loadingHost);

        Button delete = Widgets.danger("Hapus", VaadinIcon.TRASH);
        delete.addClickListener(e -> confirmDelete());
        Button edit = new Button("Ubah", VaadinIcon.EDIT.create());
        edit.addClickListener(e -> {
            if (busy) {
                Toasts.info("Tunggu proses AI selesai dulu.");
                return;
            }
            close();
            dialogs.openEditor(userId, this.entry, onChanged);
        });
        Button memory = Widgets.tertiary("Simpan ke P3K", VaadinIcon.HEART);
        memory.getElement().setAttribute("title", "Simpan jurnal ini sebagai kenangan di Kotak P3K Emosional");
        memory.addClickListener(e -> {
            try {
                comfort.saveEntryAsMemory(userId, this.entry.getId());
                Toasts.success("Tersimpan di Kotak P3K sebagai kenangan baik.");
            } catch (DomainException ex) {
                Toasts.error(ex.getMessage());
            }
        });
        Button closeButton = Widgets.tertiary("Tutup");
        closeButton.addClickListener(e -> close());
        getFooter().add(delete, memory, edit, closeButton);

        render();
    }

    /** Dipanggil setelah "Simpan & analisis". */
    public void analyzeNow() {
        runAi("AI sedang membaca jurnalmu…", () -> journals.analyze(userId, entry.getId(), false),
                "Mood selesai dianalisis.");
    }

    private void render() {
        setHeaderTitle(entry.getTitle());
        body.removeAll();

        Div meta = new Div(new Span(DateFormatter.full(entry.getEntryDate())));
        meta.addClassName("rk-entry-meta");
        body.add(meta);
        body.add(metaChips());

        Div text = new Div(new Span(entry.getContent()));
        text.addClassName("rk-journal-text");
        body.add(text);

        body.add(analysisSection());
        body.add(reflectionSection());

        Paragraph note = new Paragraph("Hasil AI hanyalah bahan refleksi, bukan diagnosis medis atau psikologis. "
                + "Saat dianalisis, teks jurnal ini dikirim ke layanan AI yang diatur di konfigurasi aplikasi.");
        note.addClassName("rk-note");
        body.add(note);
    }

    /** Kategori, tag, dan faktor pemicu jurnal ini sebagai deretan chip kecil. */
    private Div metaChips() {
        Div chips = new Div();
        chips.addClassName("rk-meta-chips");
        if (entry.getCategory() != null) {
            Span c = new Span(entry.getCategory().emoji() + " " + entry.getCategory().label());
            c.addClassNames("rk-pill", "category");
            chips.add(c);
        }
        entry.tagList().forEach(t -> {
            Span tag = new Span("#" + t);
            tag.addClassNames("rk-pill", "tag");
            chips.add(tag);
        });
        entry.allTriggers().forEach(t -> {
            Span trig = new Span("\u26A1 " + t);
            trig.addClassNames("rk-pill", "trigger");
            chips.add(trig);
        });
        chips.setVisible(chips.getChildren().findAny().isPresent());
        return chips;
    }

    private Div analysisSection() {
        if (!entry.isAnalyzed()) {
            Div box = new Div();
            box.addClassName("rk-reflect");
            Button analyze = Widgets.primary("Analisis mood", VaadinIcon.MAGIC);
            analyze.setEnabled(!busy);
            analyze.addClickListener(e -> analyzeNow());
            box.add(Widgets.dialogHeading("Mood belum dianalisis"),
                    new Paragraph("AI akan membaca jurnal ini dan menebak suasana hatimu."), analyze);
            return box;
        }
        Div box = new Div();
        box.addClassNames("rk-analysis", MoodPresenter.cssClass(entry.getMood()));

        int confidence = entry.getMoodConfidence() == null ? 0 : entry.getMoodConfidence();
        Integer score = entry.scoreOrNull();
        H3 headline = new H3("Analisis AI: " + MoodPresenter.label(entry.getMood())
                + (score == null ? "" : ", skor " + score + " dari 5"));
        headline.addClassName("rk-analysis-title");
        Div top = new Div(Widgets.moodChip(entry.getMood(), true), new Span("Keyakinan " + confidence + "%"));
        top.addClassName("rk-card-head");
        Div fill = new Div();
        fill.getStyle().set("width", confidence + "%");
        Div meter = new Div(fill);
        meter.addClassName("rk-meter");
        box.add(top, headline, meter);

        if (!entry.keywordList().isEmpty()) {
            Div keywords = new Div();
            keywords.addClassName("rk-keywords");
            entry.keywordList().forEach(k -> keywords.add(new Span(k)));
            box.add(keywords);
        }
        if (entry.getMoodReason() != null && !entry.getMoodReason().isBlank()) {
            Div reason = new Div(new Span(entry.getMoodReason()));
            reason.addClassName("reason");
            box.add(reason);
        }
        if (!entry.aiTriggerList().isEmpty()) {
            Div trig = new Div();
            trig.addClassName("rk-meta-chips");
            Span label = new Span("Faktor terbaca:");
            label.addClassName("rk-field-label");
            trig.add(label);
            entry.aiTriggerList().forEach(t -> {
                Span chip = new Span("\u26A1 " + t);
                chip.addClassNames("rk-pill", "trigger");
                trig.add(chip);
            });
            box.add(trig);
        }
        Button again = Widgets.tertiary("Analisis ulang", VaadinIcon.REFRESH);
        again.setEnabled(!busy);
        again.addClickListener(e -> runAi("AI sedang menganalisis ulang…",
                () -> journals.analyze(userId, entry.getId(), true), "Analisis diperbarui."));
        box.add(again);
        return box;
    }

    private Div reflectionSection() {
        Div box = new Div();
        box.addClassName("rk-reflect");
        if (!entry.hasReflection()) {
            Button ask = Widgets.primary("Minta refleksi AI", VaadinIcon.LIGHTBULB);
            ask.setEnabled(!busy);
            ask.addClickListener(e -> runAi("AI sedang menyiapkan refleksi…",
                    () -> journals.reflect(userId, entry.getId(), false), "Refleksi siap."));
            box.add(Widgets.dialogHeading("Refleksi"),
                    new Paragraph("Dapatkan sudut pandang, pertanyaan untuk dipikirkan, dan satu langkah kecil."), ask);
            return box;
        }
        H3 reflectTitle = new H3("Refleksi untukmu");
        reflectTitle.addClassName("rk-reflect-title");
        box.add(reflectTitle, new Paragraph(entry.getReflection()));
        if (!entry.questionList().isEmpty()) {
            OrderedList questions = new OrderedList();
            questions.addClassName("rk-list");
            entry.questionList().forEach(q -> questions.add(new ListItem(q)));
            box.add(Widgets.dialogHeading("Pertanyaan untuk dipikirkan"), questions);
        }
        if (entry.getReflectionStep() != null && !entry.getReflectionStep().isBlank()) {
            Div step = new Div(new Span("Langkah kecil: " + entry.getReflectionStep()));
            step.addClassName("step");
            box.add(step);
        }
        if (entry.getReflectionAffirmation() != null && !entry.getReflectionAffirmation().isBlank()) {
            Div affirmation = new Div(new Span("\u201C" + entry.getReflectionAffirmation() + "\u201D"));
            affirmation.addClassName("rk-affirmation");
            box.add(affirmation);
        }
        Button again = Widgets.tertiary("Buat ulang refleksi", VaadinIcon.REFRESH);
        again.setEnabled(!busy);
        again.addClickListener(e -> runAi("AI sedang menyiapkan refleksi baru…",
                () -> journals.reflect(userId, entry.getId(), true), "Refleksi diperbarui."));
        box.add(again);
        return box;
    }

    private void runAi(String message, Supplier<JournalEntry> work, String doneMessage) {
        if (busy) {
            return;
        }
        busy = true;
        render();
        loadingHost.removeAll();
        Div loading = Widgets.loading(message);
        loading.setVisible(true);
        loadingHost.add(loading);

        runner.run(UI.getCurrent(), work,
                result -> {
                    entry = result;
                    Toasts.success(doneMessage);
                    onChanged.run();
                    MoodTheme.refresh(journals, userId);
                },
                Toasts::error,
                () -> {
                    busy = false;
                    loadingHost.removeAll();
                    render();
                });
    }

    private void confirmDelete() {
        if (busy) {
            Toasts.info("Tunggu proses AI selesai dulu.");
            return;
        }
        Confirm.ask("Hapus jurnal ini?",
                "\"" + entry.getTitle() + "\" beserta hasil analisis dan refleksinya akan dihapus permanen.",
                "Hapus", true, () -> {
                    try {
                        journals.delete(userId, entry.getId());
                        Toasts.success("Jurnal dihapus.");
                        close();
                        onChanged.run();
                        MoodTheme.refresh(journals, userId);
                    } catch (DomainException ex) {
                        Toasts.error(ex.getMessage());
                    }
                });
    }
}

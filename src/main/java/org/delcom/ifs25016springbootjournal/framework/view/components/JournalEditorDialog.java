package org.delcom.ifs25016springbootjournal.framework.view.components;

import com.vaadin.flow.component.html.NativeButton;
import com.vaadin.flow.component.select.Select;
import org.delcom.ifs25016springbootjournal.domain.entity.JournalCategory;
import org.delcom.ifs25016springbootjournal.domain.model.EntryMeta;
import org.delcom.ifs25016springbootjournal.domain.model.Triggers;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.exception.DomainException;
import org.delcom.ifs25016springbootjournal.usecase.JournalUseCase;

import java.time.LocalDate;
import java.util.function.BiConsumer;

/** Form menulis atau mengubah jurnal, dengan validasi per kolom sebelum menyentuh use case. */
public class JournalEditorDialog extends Dialog {

    private final JournalUseCase journals;
    private final int userId;
    private final JournalEntry existing;
    private final LocalDate today;
    private final BiConsumer<JournalEntry, Boolean> onSaved;

    private final DatePicker date = new DatePicker("Tanggal");
    private final TextField title = new TextField("Judul");
    private final TextArea content = new TextArea("Ceritamu");
    private final Select<JournalCategory> category = new Select<>();
    private final TextField tags = new TextField("Tag");
    private final TextField customTriggers = new TextField("Pemicu lain");
    private final Set<String> selectedTriggers = new LinkedHashSet<>();

    /**
     * @param existing null untuk jurnal baru
     * @param onSaved  menerima jurnal yang tersimpan dan flag "lanjut analisis"
     */
    public JournalEditorDialog(JournalUseCase journals, int userId, JournalEntry existing, LocalDate today,
                               BiConsumer<JournalEntry, Boolean> onSaved) {
        this.journals = journals;
        this.userId = userId;
        this.existing = existing;
        this.today = today;
        this.onSaved = onSaved;

        setHeaderTitle(existing == null ? "Tulis jurnal" : "Ubah jurnal");
        setCloseOnOutsideClick(false);

        date.setMax(today);
        date.setLocale(Widgets.INDONESIAN);
        date.setI18n(Widgets.datePickerI18n());
        date.setValue(existing == null ? today : existing.getEntryDate());
        date.setRequiredIndicatorVisible(true);

        title.setMaxLength(JournalUseCase.MAX_TITLE);
        title.setPlaceholder("Misalnya: Presentasi hari ini");
        title.setRequiredIndicatorVisible(true);
        title.setValueChangeMode(ValueChangeMode.EAGER);
        title.setWidthFull();

        content.setMaxLength(JournalUseCase.MAX_CONTENT);
        content.setMinHeight("220px");
        content.setMaxHeight("50vh");
        content.setPlaceholder("Apa yang terjadi hari ini, dan bagaimana perasaanmu?");
        content.setHelperText("Minimal " + JournalUseCase.MIN_CONTENT + " karakter.");
        content.setRequiredIndicatorVisible(true);
        content.setValueChangeMode(ValueChangeMode.EAGER);
        content.setWidthFull();

        category.setLabel("Kategori");
        category.setItems(JournalCategory.values());
        category.setItemLabelGenerator(c -> c == null ? "Tanpa kategori" : c.emoji() + " " + c.label());
        category.setEmptySelectionAllowed(true);
        category.setEmptySelectionCaption("Tanpa kategori");
        category.setWidthFull();

        tags.setPlaceholder("kampus, tugas akhir (pisahkan dengan koma)");
        tags.setHelperText("Maksimal " + JournalUseCase.MAX_TAGS + " tag, tiap tag maksimal "
                + JournalUseCase.MAX_TAG_LENGTH + " karakter.");
        tags.setWidthFull();
        customTriggers.setPlaceholder("mis. presentasi, macet");
        customTriggers.setWidthFull();

        if (existing != null) {
            title.setValue(existing.getTitle());
            content.setValue(existing.getContent());
            category.setValue(existing.getCategory());
            tags.setValue(String.join(", ", existing.tagList()));
            List<String> own = new ArrayList<>(existing.triggerList());
            List<String> custom = new ArrayList<>();
            for (String t : own) {
                if (Triggers.PRESETS.stream().anyMatch(p -> p.equalsIgnoreCase(t))) {
                    selectedTriggers.add(Triggers.PRESETS.stream().filter(p -> p.equalsIgnoreCase(t)).findFirst().get());
                } else {
                    custom.add(t);
                }
            }
            customTriggers.setValue(String.join(", ", custom));
        }

        Div triggerChips = new Div();
        triggerChips.addClassName("rk-trigger-chips");
        for (String preset : Triggers.PRESETS) {
            NativeButton chip = new NativeButton(preset);
            chip.getElement().setAttribute("type", "button");
            markChip(chip, selectedTriggers.contains(preset));
            chip.addClickListener(e -> {
                if (!selectedTriggers.remove(preset)) {
                    selectedTriggers.add(preset);
                }
                markChip(chip, selectedTriggers.contains(preset));
            });
            triggerChips.add(chip);
        }
        Span triggerLabel = new Span("Apa yang memengaruhi harimu? (opsional)");
        triggerLabel.addClassName("rk-field-label");
        Div triggerBox = new Div(triggerLabel, triggerChips, customTriggers);
        triggerBox.addClassName("rk-trigger-box");

        Div body = new Div(date, title, content, category, tags, triggerBox);
        body.addClassNames("rk-dialog-body", "rk-form");
        add(body);

        Button cancel = Widgets.tertiary("Batal");
        cancel.addClickListener(e -> close());
        Button save = new Button("Simpan");
        save.addClickListener(e -> save(false));
        Button saveAnalyze = Widgets.primary("Simpan & analisis", VaadinIcon.MAGIC);
        saveAnalyze.addClickListener(e -> save(true));
        getFooter().add(cancel, save, saveAnalyze);
    }

    private static void markChip(NativeButton chip, boolean on) {
        if (on) {
            chip.getElement().setAttribute("selected", "");
        } else {
            chip.getElement().removeAttribute("selected");
        }
        chip.getElement().setAttribute("aria-pressed", String.valueOf(on));
    }

    private static List<String> splitCsv(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split("[,\\n]")).map(String::trim).filter(x -> !x.isEmpty()).toList();
    }

    private EntryMeta meta() {
        List<String> triggers = new ArrayList<>(selectedTriggers);
        triggers.addAll(splitCsv(customTriggers.getValue()));
        return new EntryMeta(category.getValue(), splitCsv(tags.getValue()), triggers);
    }

    private boolean validate() {
        boolean ok = true;

        LocalDate d = date.getValue();
        if (d == null) {
            date.setInvalid(true);
            date.setErrorMessage("Tanggal wajib diisi.");
            ok = false;
        } else if (d.isAfter(today)) {
            date.setInvalid(true);
            date.setErrorMessage("Tanggal tidak boleh di masa depan.");
            ok = false;
        } else {
            date.setInvalid(false);
        }

        String t = title.getValue() == null ? "" : title.getValue().trim();
        if (t.isEmpty()) {
            title.setInvalid(true);
            title.setErrorMessage("Judul wajib diisi.");
            ok = false;
        } else {
            title.setInvalid(false);
        }

        String c = content.getValue() == null ? "" : content.getValue().trim();
        if (c.length() < JournalUseCase.MIN_CONTENT) {
            content.setInvalid(true);
            content.setErrorMessage("Ceritamu terlalu pendek. Tulis minimal " + JournalUseCase.MIN_CONTENT
                    + " karakter agar bisa dianalisis.");
            ok = false;
        } else {
            content.setInvalid(false);
        }
        return ok;
    }

    private void save(boolean analyze) {
        if (!validate()) {
            return;
        }
        try {
            JournalEntry saved = existing == null
                    ? journals.create(userId, title.getValue(), content.getValue(), date.getValue(), meta())
                    : journals.update(userId, existing.getId(), title.getValue(), content.getValue(), date.getValue(), meta());
            Toasts.success(existing == null ? "Jurnal disimpan." : "Perubahan disimpan.");
            close();
            onSaved.accept(saved, analyze);
        } catch (DomainException ex) {
            Toasts.error(ex.getMessage());
        }
    }
}

package org.delcom.ifs25016springbootjournal.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.domain.exception.DomainException;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.ExportFile;
import org.delcom.ifs25016springbootjournal.domain.model.Insights.ExportFormat;
import org.delcom.ifs25016springbootjournal.framework.auth.AuthSession;
import org.delcom.ifs25016springbootjournal.framework.view.components.AbstractPage;
import org.delcom.ifs25016springbootjournal.framework.view.components.BrowserActions;
import org.delcom.ifs25016springbootjournal.framework.view.components.Toasts;
import org.delcom.ifs25016springbootjournal.framework.view.components.Widgets;
import org.delcom.ifs25016springbootjournal.usecase.ExportUseCase;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

/** Ekspor jurnal pribadi ke CSV, JSON, atau Markdown. */
@Route(value = "export", layout = MainLayout.class)
@PageTitle("Ekspor · RefleksiKu")
public class ExportView extends AbstractPage {

    private final ExportUseCase export;

    public ExportView(AuthSession auth, ExportUseCase export) {
        super(auth);
        this.export = export;
    }

    @Override
    protected void render(User user) {
        add(pageHead("Ekspor jurnal", "Unduh salinan jurnalmu beserta analisis dan refleksinya. Hanya jurnal milikmu yang ikut."));

        RadioButtonGroup<ExportFormat> format = new RadioButtonGroup<>();
        format.setLabel("Format");
        format.setItems(ExportFormat.values());
        format.setItemLabelGenerator(f -> switch (f) {
            case CSV -> "CSV (dibuka di Excel atau Google Sheets)";
            case JSON -> "JSON (untuk pengembang atau cadangan)";
            case MARKDOWN -> "Markdown (mudah dibaca dan dicetak)";
        });
        format.setValue(ExportFormat.MARKDOWN);

        DatePicker from = datePicker("Dari tanggal");
        DatePicker to = datePicker("Sampai tanggal");
        Paragraph hint = new Paragraph("Kosongkan tanggal untuk mengekspor semua jurnal.");
        hint.addClassName("rk-note");

        Button go = Widgets.primary("Unduh", VaadinIcon.DOWNLOAD);
        go.addClickListener(e -> {
            try {
                ExportFile file = export.export(user.getId(), format.getValue(), from.getValue(), to.getValue());
                BrowserActions.download(file.filename(), file.mime(), new String(file.content(), StandardCharsets.UTF_8));
                Toasts.success(file.entryCount() + " jurnal diekspor ke " + file.filename() + ".");
            } catch (DomainException ex) {
                Toasts.error(ex.getMessage());
            }
        });

        Div form = new Div(format, from, to, hint, go);
        form.addClassName("rk-form");
        add(Widgets.card("Pilih format dan rentang", null, form));
    }

    private static DatePicker datePicker(String label) {
        DatePicker p = new DatePicker(label);
        p.setLocale(Widgets.INDONESIAN);
        p.setI18n(Widgets.datePickerI18n());
        p.setClearButtonVisible(true);
        p.setMax(LocalDate.now());
        return p;
    }
}

package org.delcom.ifs25016springbootjournal.framework.view.components;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Input;
import com.vaadin.flow.component.html.NativeLabel;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.data.value.ValueChangeMode;

/**
 * Kolom isian HTML asli (bukan web component) dengan label dan pesan error. Dipakai di halaman
 * login/register agar elemen {@code <input id="...">} mudah dijangkau oleh UI test dan password manager.
 */
public class NativeField extends Div {

    private final Input input = new Input();
    private final Span error = new Span();

    public NativeField(String id, String label, String type, String autocomplete) {
        addClassName("rk-field");
        NativeLabel nativeLabel = new NativeLabel(label);
        nativeLabel.getElement().setAttribute("for", id);

        input.setId(id);
        input.setType(type);
        input.getElement().setAttribute("autocomplete", autocomplete);
        input.getElement().setAttribute("name", id);
        input.addClassName("rk-input");
        // EAGER: nilai ikut terkirim tiap ketukan, jadi tombol Enter langsung membawa isi terbaru.
        input.setValueChangeMode(ValueChangeMode.EAGER);

        error.addClassName("rk-field-error");
        error.getElement().setAttribute("role", "alert");
        error.setVisible(false);
        add(nativeLabel, input, error);
    }

    public String getValue() {
        return input.getValue() == null ? "" : input.getValue();
    }

    public void setError(String message) {
        error.setText(message);
        error.setVisible(true);
        input.getElement().setAttribute("aria-invalid", "true");
    }

    public void clearError() {
        error.setVisible(false);
        input.getElement().removeAttribute("aria-invalid");
    }

    public void focusInput() {
        input.focus();
    }
}

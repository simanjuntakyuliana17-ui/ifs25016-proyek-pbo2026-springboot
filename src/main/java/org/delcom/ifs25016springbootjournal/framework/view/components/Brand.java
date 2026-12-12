package org.delcom.ifs25016springbootjournal.framework.view.components;

import com.vaadin.flow.component.Html;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;

/** Logo dan nama aplikasi. Warna lingkaran logo mengikuti tema mood (lihat styles.css). */
public final class Brand {

    public static final String NAME = "RefleksiKu";

    private Brand() {
    }

    public static Html mark() {
        return new Html("<svg class=\"rk-brand-mark\" viewBox=\"0 0 40 40\" aria-hidden=\"true\">"
                + "<circle class=\"ring\" cx=\"20\" cy=\"20\" r=\"20\"></circle>"
                + "<path class=\"page\" d=\"M12 11h12a4 4 0 0 1 4 4v14H16a4 4 0 0 1-4-4V11z\"></path></svg>");
    }

    public static Div row() {
        Span name = new Span(NAME);
        name.addClassName("rk-brand-name");
        Div row = new Div(mark(), name);
        row.addClassName("rk-brand");
        return row;
    }
}

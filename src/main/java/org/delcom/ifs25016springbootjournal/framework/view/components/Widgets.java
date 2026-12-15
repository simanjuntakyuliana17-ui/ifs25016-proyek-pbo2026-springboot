package org.delcom.ifs25016springbootjournal.framework.view.components;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.progressbar.ProgressBar;
import org.delcom.ifs25016springbootjournal.adapter.presenter.MoodPresenter;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;

import com.vaadin.flow.component.datepicker.DatePicker;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Potongan UI kecil yang dipakai di banyak halaman. */
public final class Widgets {

    public static final Locale INDONESIAN = Locale.forLanguageTag("id-ID");

    private Widgets() {
    }

    /** Menandai bahasa dokumen dan memberi landmark pada indikator koneksi bawaan Vaadin. */
    public static void preparePage(UI ui) {
        ui.getPage().executeJs("""
                document.documentElement.setAttribute('lang', 'id');
                const mark = (tries) => {
                    const el = document.querySelector('vaadin-connection-indicator');
                    if (el) {
                        el.setAttribute('role', 'region');
                        el.setAttribute('aria-label', 'Status koneksi');
                    } else if (tries > 0) {
                        setTimeout(() => mark(tries - 1), 200);
                    }
                };
                mark(25);
                """);
    }

    /** Teks kalender berbahasa Indonesia; minggu dimulai hari Senin. */
    public static DatePicker.DatePickerI18n datePickerI18n() {
        DatePicker.DatePickerI18n i18n = new DatePicker.DatePickerI18n();
        i18n.setMonthNames(List.of("Januari", "Februari", "Maret", "April", "Mei", "Juni", "Juli",
                "Agustus", "September", "Oktober", "November", "Desember"));
        i18n.setWeekdays(List.of("Minggu", "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu"));
        i18n.setWeekdaysShort(List.of("Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab"));
        i18n.setFirstDayOfWeek(1);
        i18n.setToday("Hari ini");
        i18n.setCancel("Batal");
        return i18n;
    }

    /** Pil berisi emoji dan nama mood, berwarna sesuai mood. */
    public static Span moodChip(Mood mood, boolean large) {
        Span chip = new Span();
        chip.addClassNames("rk-chip", MoodPresenter.cssClass(mood));
        if (large) {
            chip.addClassName("lg");
        }
        Span emoji = new Span(MoodPresenter.emoji(mood));
        emoji.addClassName("rk-chip-emoji");
        emoji.getElement().setAttribute("aria-hidden", "true");
        chip.add(emoji, new Span(MoodPresenter.label(mood)));
        return chip;
    }

    /** Kartu angka. {@code mood != null} mewarnai kartu dengan warna mood itu. */
    public static Div statCard(String value, String label) {
        Div card = new Div();
        card.addClassName("rk-stat");
        Div v = new Div(new Span(value));
        v.addClassName("rk-stat-value");
        Div l = new Div(new Span(label));
        l.addClassName("rk-stat-label");
        card.add(v, l);
        return card;
    }

    public static Div moodStatCard(Mood mood, String label) {
        Div card = new Div();
        card.addClassNames("rk-stat", "mood", MoodPresenter.cssClass(mood));
        Div v = new Div(new Span(MoodPresenter.emoji(mood)), new Span(MoodPresenter.label(mood)));
        v.addClassName("rk-stat-value");
        Div l = new Div(new Span(label));
        l.addClassName("rk-stat-label");
        card.add(v, l);
        return card;
    }

    public static Div emptyStatCard(String label) {
        Div card = statCard("–", label);
        card.addClassName("empty");
        return card;
    }

    /** Keadaan kosong yang mengajak melakukan sesuatu. {@code action} boleh null. */
    public static Div emptyState(VaadinIcon icon, String title, String text, Button action) {
        Div box = new Div();
        box.addClassName("rk-empty");
        Div iconWrap = new Div(icon.create());
        iconWrap.addClassName("rk-empty-icon");
        box.add(iconWrap, new H2(title), new Paragraph(text));
        if (action != null) {
            box.add(action);
        }
        return box;
    }

    /** Judul kecil di dalam halaman (level 2), agar urutan heading tidak melompat setelah judul halaman. */
    public static H2 subheading(String text) {
        H2 heading = new H2(text);
        heading.addClassName("rk-subhead");
        return heading;
    }

    /** Judul kecil di dalam dialog (level 3), di bawah judul dialog. */
    public static H3 dialogHeading(String text) {
        H3 heading = new H3(text);
        heading.addClassName("rk-subhead");
        return heading;
    }

    /** Indikator loading tak-tentu dengan keterangan; {@code setVisible(false)} untuk menyembunyikan. */
    public static Div loading(String message) {
        Div box = new Div();
        box.addClassName("rk-loading");
        ProgressBar bar = new ProgressBar();
        bar.setIndeterminate(true);
        bar.getElement().setAttribute("aria-label", message);
        Span text = new Span(message);
        text.getElement().setAttribute("role", "status");
        box.add(bar, text);
        box.setVisible(false);
        return box;
    }

    /** Kartu putih berjudul; {@code subtitle} boleh null. */
    public static Div card(String title, String subtitle, com.vaadin.flow.component.Component... content) {
        Div card = new Div();
        card.addClassName("rk-card");
        Span t = new Span(title);
        t.addClassName("rk-card-title");
        Div heading = new Div(t);
        if (subtitle != null) {
            Span sub = new Span(subtitle);
            sub.addClassName("rk-card-sub");
            heading.add(new Div(sub));
        }
        Div head = new Div(heading);
        head.addClassName("rk-card-head");
        card.add(head);
        card.add(content);
        return card;
    }

    public static Button primary(String text) {
        Button b = new Button(text);
        b.addThemeName("primary");
        return b;
    }

    public static Button primary(String text, VaadinIcon icon) {
        Button b = new Button(text, icon.create());
        b.addThemeName("primary");
        return b;
    }

    public static Button tertiary(String text) {
        Button b = new Button(text);
        b.addThemeName("tertiary");
        return b;
    }

    public static Button tertiary(String text, VaadinIcon icon) {
        Button b = new Button(text, icon.create());
        b.addThemeName("tertiary");
        return b;
    }

    public static Button danger(String text, VaadinIcon icon) {
        Button b = new Button(text, icon.create());
        b.addThemeName("error");
        b.addThemeName("tertiary");
        return b;
    }

    /** Batang jumlah per mood, diurutkan sesuai urutan enum. Mood yang 0 tetap tampil agar mudah dibandingkan. */
    public static Div moodBars(Map<Mood, Long> counts) {
        long max = 1;
        for (long c : counts.values()) {
            max = Math.max(max, c);
        }
        Div wrap = new Div();
        wrap.addClassName("rk-bars");
        for (Mood m : Mood.values()) {
            long count = counts.getOrDefault(m, 0L);
            Div row = new Div();
            row.addClassNames("rk-bar-row", MoodPresenter.cssClass(m));

            Div label = new Div(new Span(MoodPresenter.emoji(m)), new Span(MoodPresenter.label(m)));
            label.addClassName("rk-bar-label");

            Div fill = new Div();
            fill.addClassName("rk-bar-fill");
            fill.getStyle().set("width", (count * 100.0 / max) + "%");
            Div track = new Div(fill);
            track.addClassName("rk-bar-track");

            Div number = new Div(new Span(String.valueOf(count)));
            number.addClassName("rk-bar-count");
            row.add(label, track, number);
            wrap.add(row);
        }
        return wrap;
    }
}

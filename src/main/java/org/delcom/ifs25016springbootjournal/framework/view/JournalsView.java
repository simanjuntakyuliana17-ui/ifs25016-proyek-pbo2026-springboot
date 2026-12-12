package org.delcom.ifs25016springbootjournal.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.NativeButton;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.delcom.ifs25016springbootjournal.adapter.presenter.MoodPresenter;
import org.delcom.ifs25016springbootjournal.domain.entity.JournalCategory;
import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.domain.model.JournalQuery;
import org.delcom.ifs25016springbootjournal.framework.auth.AuthSession;
import org.delcom.ifs25016springbootjournal.framework.view.components.AbstractPage;
import org.delcom.ifs25016springbootjournal.framework.view.components.EntryCard;
import org.delcom.ifs25016springbootjournal.framework.view.components.JournalDialogs;
import org.delcom.ifs25016springbootjournal.framework.view.components.Toasts;
import org.delcom.ifs25016springbootjournal.framework.view.components.Widgets;
import org.delcom.ifs25016springbootjournal.usecase.JournalUseCase;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Route(value = "journals", layout = MainLayout.class)
@PageTitle("Jurnal · RefleksiKu")
public class JournalsView extends AbstractPage {

    private static final int PAGE_SIZE = 10;

    private final JournalUseCase journals;
    private final JournalDialogs dialogs;

    private final Map<Mood, NativeButton> moodButtons = new LinkedHashMap<>();
    private NativeButton allButton;
    private final DatePicker from = new DatePicker("Dari tanggal");
    private final DatePicker to = new DatePicker("Sampai tanggal");
    private final TextField search = new TextField("Cari");
    private final Select<Boolean> order = new Select<>();
    private final Select<JournalCategory> category = new Select<>();
    private final Select<String> tag = new Select<>();
    private final Div list = new Div();
    private final Span count = new Span();
    private final Div more = new Div();

    private int userId;
    private Mood mood;
    private int loaded = PAGE_SIZE;
    private boolean updatingControls;

    public JournalsView(AuthSession auth, JournalUseCase journals, JournalDialogs dialogs) {
        super(auth);
        this.journals = journals;
        this.dialogs = dialogs;
        configureControls();
    }

    @Override
    protected void render(User user) {
        userId = user.getId();
        Button write = Widgets.primary("Tulis jurnal", VaadinIcon.PLUS);
        write.addClickListener(e -> dialogs.openEditor(userId, null, this::refreshList));
        add(pageHead("Jurnal", "Riwayat tulisanmu. Saring berdasarkan mood, tanggal, atau kata kunci.", write));

        updatingControls = true;
        try {
            tag.setItems(journals.allTags(userId));
        } finally {
            updatingControls = false;
        }
        add(moodFilter());
        add(toolbar());

        count.addClassName("rk-note");
        list.addClassNames("rk-stack");
        more.getStyle().set("text-align", "center");
        more.getStyle().set("margin-top", "16px");
        Div countRow = new Div(count);
        countRow.getStyle().set("margin", "6px 0 14px");
        add(countRow, list, more);
        refreshList();
    }

    private Div moodFilter() {
        Div filter = new Div();
        filter.addClassName("rk-filter");
        filter.getElement().setAttribute("role", "group");
        filter.getElement().setAttribute("aria-label", "Saring berdasarkan mood");

        moodButtons.clear();
        allButton = new NativeButton("Semua");
        allButton.addClickListener(e -> selectMood(null));
        filter.add(allButton);
        for (Mood m : Mood.values()) {
            NativeButton b = new NativeButton(MoodPresenter.emoji(m) + " " + MoodPresenter.label(m));
            b.addClassName(MoodPresenter.cssClass(m));
            b.addClickListener(e -> selectMood(m));
            moodButtons.put(m, b);
            filter.add(b);
        }
        markSelected();
        return filter;
    }

    /** Sekali saja, di constructor, agar listener tidak berlipat bila halaman dipasang ulang. */
    private void configureControls() {
        from.setLocale(Widgets.INDONESIAN);
        from.setI18n(Widgets.datePickerI18n());
        to.setLocale(Widgets.INDONESIAN);
        to.setI18n(Widgets.datePickerI18n());
        from.setClearButtonVisible(true);
        to.setClearButtonVisible(true);
        from.addValueChangeListener(e -> onFilterChanged());
        to.addValueChangeListener(e -> onFilterChanged());

        search.setPlaceholder("Kata di judul atau isi");
        search.setPrefixComponent(VaadinIcon.SEARCH.create());
        search.setClearButtonVisible(true);
        search.setValueChangeMode(ValueChangeMode.LAZY);
        search.setValueChangeTimeout(400);
        search.setWidthFull();
        search.addValueChangeListener(e -> onFilterChanged());

        category.setLabel("Kategori");
        category.setItems(JournalCategory.values());
        category.setItemLabelGenerator(c -> c == null ? "Semua kategori" : c.emoji() + " " + c.label());
        category.setEmptySelectionAllowed(true);
        category.setEmptySelectionCaption("Semua kategori");
        category.addValueChangeListener(e -> onFilterChanged());

        tag.setLabel("Tag");
        tag.setEmptySelectionAllowed(true);
        tag.setEmptySelectionCaption("Semua tag");
        tag.addValueChangeListener(e -> onFilterChanged());

        order.setLabel("Urutan");
        order.setItems(true, false);
        order.setItemLabelGenerator(newest -> newest ? "Terbaru dulu" : "Terlama dulu");
        order.setValue(true);
        order.addValueChangeListener(e -> onFilterChanged());
    }

    private Div toolbar() {
        Div searchBox = new Div(search);
        searchBox.addClassName("grow");
        Div bar = new Div(searchBox, from, to, order);
        bar.addClassName("rk-toolbar");
        bar.getStyle().set("margin-top", "16px");
        Div bar2 = new Div(category, tag);
        bar2.addClassName("rk-toolbar");
        bar2.getStyle().set("margin-top", "10px");
        return new Div(bar, bar2);
    }

    private void selectMood(Mood m) {
        mood = m;
        markSelected();
        loaded = PAGE_SIZE;
        refreshList();
    }

    private void markSelected() {
        setSelected(allButton, mood == null);
        moodButtons.forEach((m, b) -> setSelected(b, m == mood));
    }

    private static void setSelected(NativeButton button, boolean selected) {
        if (selected) {
            button.getElement().setAttribute("selected", "");
        } else {
            button.getElement().removeAttribute("selected");
        }
        button.getElement().setAttribute("aria-pressed", String.valueOf(selected));
    }

    private void onFilterChanged() {
        if (updatingControls) {
            return;
        }
        loaded = PAGE_SIZE;
        refreshList();
    }

    private JournalQuery query() {
        return JournalQuery.forUser(userId)
                .withMood(mood)
                .withCategory(category.getValue())
                .withTag(tag.getValue())
                .withRange(from.getValue(), to.getValue())
                .withKeyword(search.getValue())
                .withNewestFirst(!Boolean.FALSE.equals(order.getValue()));
    }

    private void refreshList() {
        list.removeAll();
        more.removeAll();

        if (from.getValue() != null && to.getValue() != null && from.getValue().isAfter(to.getValue())) {
            to.setInvalid(true);
            to.setErrorMessage("Tanggal akhir harus sama atau setelah tanggal awal.");
            count.setText("");
            Toasts.error("Rentang tanggal tidak valid.");
            return;
        }
        to.setInvalid(false);

        JournalQuery q = query();
        long total = journals.count(q);
        List<JournalEntry> items = journals.list(q.withPage(loaded, 0));

        if (items.isEmpty()) {
            count.setText("");
            if (journals.count(JournalQuery.forUser(userId)) == 0) {
                Button first = Widgets.primary("Tulis jurnal pertamamu", VaadinIcon.PLUS);
                first.addClickListener(e -> dialogs.openEditor(userId, null, this::refreshList));
                list.add(Widgets.emptyState(VaadinIcon.BOOK, "Belum ada jurnal",
                        "Tulis beberapa kalimat tentang hari ini. AI akan membantu membaca suasana hatimu.", first));
            } else {
                Button reset = Widgets.tertiary("Reset filter", VaadinIcon.REFRESH);
                reset.addClickListener(e -> resetFilters());
                list.add(Widgets.emptyState(VaadinIcon.SEARCH, "Tidak ada jurnal yang cocok",
                        "Coba ganti mood, rentang tanggal, atau kata kunci.", reset));
            }
            return;
        }

        count.setText(total + " jurnal ditemukan");
        items.forEach(e -> list.add(EntryCard.create(e,
                () -> dialogs.openDetail(userId, e.getId(), this::refreshList, false))));
        if (items.size() < total) {
            Button loadMore = new Button("Muat lebih banyak (" + (total - items.size()) + " lagi)");
            loadMore.addClickListener(e -> {
                loaded += PAGE_SIZE;
                refreshList();
            });
            more.add(loadMore);
        }
    }

    private void resetFilters() {
        updatingControls = true;
        try {
            mood = null;
            from.clear();
            to.clear();
            search.clear();
            category.clear();
            tag.clear();
            order.setValue(true);
            markSelected();
        } finally {
            updatingControls = false;
        }
        loaded = PAGE_SIZE;
        refreshList();
    }
}

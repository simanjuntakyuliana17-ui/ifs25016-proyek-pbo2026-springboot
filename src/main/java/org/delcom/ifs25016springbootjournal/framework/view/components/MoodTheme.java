package org.delcom.ifs25016springbootjournal.framework.view.components;

import com.vaadin.flow.component.UI;
import org.delcom.ifs25016springbootjournal.adapter.presenter.MoodPresenter;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.usecase.JournalUseCase;

/**
 * Mengganti tema warna seluruh aplikasi dengan mengubah atribut {@code data-mood} pada elemen
 * {@code <html>}. Peralihan warnanya dianimasikan oleh CSS (@property di styles.css).
 */
public final class MoodTheme {

    private MoodTheme() {
    }

    /** {@code null} berarti tema netral (biru). */
    public static void apply(Mood mood) {
        UI ui = UI.getCurrent();
        if (ui != null) {
            ui.getPage().executeJs("document.documentElement.setAttribute('data-mood', $0)",
                    MoodPresenter.themeKey(mood));
        }
    }

    /** Membaca mood jurnal terbaru milik pengguna lalu menerapkannya. */
    public static void refresh(JournalUseCase journals, int userId) {
        apply(journals.latestMood(userId).orElse(null));
    }
}

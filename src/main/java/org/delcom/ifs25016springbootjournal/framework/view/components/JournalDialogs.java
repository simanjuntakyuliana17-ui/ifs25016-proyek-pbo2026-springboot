package org.delcom.ifs25016springbootjournal.framework.view.components;

import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.exception.DomainException;
import org.delcom.ifs25016springbootjournal.usecase.ComfortBoxUseCase;
import org.delcom.ifs25016springbootjournal.usecase.JournalUseCase;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

/** Pabrik dialog jurnal; menyatukan dependensi agar halaman cukup memanggil satu method. */
@Component
public class JournalDialogs {

    private final JournalUseCase journals;
    private final ComfortBoxUseCase comfort;
    private final AsyncRunner runner;
    private final Clock clock;

    public JournalDialogs(JournalUseCase journals, ComfortBoxUseCase comfort, AsyncRunner runner, Clock clock) {
        this.journals = journals;
        this.comfort = comfort;
        this.runner = runner;
        this.clock = clock;
    }

    /**
     * @param existing  null untuk jurnal baru
     * @param onChanged dipanggil setelah data berubah agar halaman pemanggil memuat ulang
     */
    public void openEditor(int userId, JournalEntry existing, Runnable onChangedRaw) {
        Runnable onChanged = () -> {
            onChangedRaw.run();
            org.delcom.ifs25016springbootjournal.framework.view.MainLayout.refreshUser();
        };
        new JournalEditorDialog(journals, userId, existing, LocalDate.now(clock), (saved, analyze) -> {
            onChanged.run();
            MoodTheme.refresh(journals, userId);
            if (analyze) {
                openDetail(userId, saved.getId(), onChanged, true);
            }
        }).open();
    }

    public void openDetail(int userId, int entryId, Runnable onChangedRaw, boolean analyzeNow) {
        Runnable onChanged = () -> {
            onChangedRaw.run();
            org.delcom.ifs25016springbootjournal.framework.view.MainLayout.refreshUser();
        };
        try {
            JournalEntry entry = journals.get(userId, entryId);
            JournalDetailDialog dialog = new JournalDetailDialog(journals, comfort, runner, this, userId, entry, onChanged);
            dialog.open();
            if (analyzeNow) {
                dialog.analyzeNow();
            }
        } catch (DomainException ex) {
            Toasts.error(ex.getMessage());
        }
    }
}

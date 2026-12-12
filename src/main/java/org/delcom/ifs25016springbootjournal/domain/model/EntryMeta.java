package org.delcom.ifs25016springbootjournal.domain.model;

import org.delcom.ifs25016springbootjournal.domain.entity.JournalCategory;

import java.util.List;

/** Metadata pilihan pengguna untuk satu jurnal: kategori, tag bebas, dan faktor pemicu. */
public record EntryMeta(JournalCategory category, List<String> tags, List<String> triggers) {

    public static final EntryMeta EMPTY = new EntryMeta(null, List.of(), List.of());

    public EntryMeta {
        tags = tags == null ? List.of() : List.copyOf(tags);
        triggers = triggers == null ? List.of() : List.copyOf(triggers);
    }
}

package org.delcom.ifs25016springbootjournal.usecase;

import org.delcom.ifs25016springbootjournal.domain.entity.ComfortItem;
import org.delcom.ifs25016springbootjournal.domain.entity.ComfortKind;
import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.exception.EntityNotFoundException;
import org.delcom.ifs25016springbootjournal.domain.exception.ValidationException;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.ComfortNote;
import org.delcom.ifs25016springbootjournal.domain.model.JournalQuery;
import org.delcom.ifs25016springbootjournal.domain.port.IJournalAiService;
import org.delcom.ifs25016springbootjournal.domain.repository.IComfortItemRepository;
import org.delcom.ifs25016springbootjournal.domain.repository.IJournalEntryRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Kotak P3K Emosional: koleksi pribadi penenang, teknik pertolongan pertama, dan pesan penghiburan dari AI. */
public class ComfortBoxUseCase {

    public static final int MAX_TITLE = 80;
    public static final int MAX_CONTENT = 600;
    public static final int MAX_ITEMS = 100;
    static final int NOTE_EXCERPTS = 3;
    static final int EXCERPT_LENGTH = 220;

    /** Teknik pertolongan pertama bawaan. */
    public record Technique(String title, String description, List<String> steps) {
    }

    private static final Technique BOX_BREATHING = new Technique("Napas kotak (4-4-4-4)",
            "Menenangkan sistem saraf dalam dua menit.",
            List.of("Tarik napas lewat hidung selama 4 hitungan.", "Tahan 4 hitungan.",
                    "Hembuskan perlahan lewat mulut 4 hitungan.", "Tahan 4 hitungan, ulangi 5 kali."));
    private static final Technique GROUNDING = new Technique("Grounding 5-4-3-2-1",
            "Membawa pikiran kembali ke saat ini.",
            List.of("Sebutkan 5 hal yang kamu lihat.", "Sentuh 4 benda dan rasakan teksturnya.",
                    "Dengarkan 3 suara di sekitarmu.", "Cium 2 aroma.", "Rasakan 1 hal di mulutmu."));
    private static final Technique GRATITUDE = new Technique("Tiga hal kecil",
            "Menggeser perhatian ke hal yang masih baik.",
            List.of("Tulis tiga hal kecil yang berjalan baik hari ini.", "Bacalah pelan-pelan satu per satu."));
    private static final Technique WATER_STRETCH = new Technique("Air dan peregangan",
            "Mengembalikan kebutuhan dasar tubuh.",
            List.of("Minum segelas air.", "Regangkan leher, bahu, dan punggung satu menit.", "Berdiri dan tarik napas dalam."));
    private static final Technique WALK = new Technique("Jalan 10 menit",
            "Gerak ringan membantu meredakan ketegangan.",
            List.of("Keluar ruangan tanpa membawa pekerjaan.", "Berjalan pelan 10 menit sambil memperhatikan sekitar."));
    private static final Technique REACH_OUT = new Technique("Hubungi seseorang",
            "Terhubung dengan orang lain meringankan beban.",
            List.of("Pilih satu orang yang kamu percaya.", "Kirim pesan sederhana: \"Lagi butuh ngobrol sebentar, bisa?\""));
    private static final Technique CHOOSE_PAUSE = new Technique("Jeda sebelum bereaksi",
            "Memberi ruang agar tanggapanmu tidak dikuasai emosi.",
            List.of("Jauhi pemicunya 10 menit.", "Tulis semua yang ingin kamu katakan, tanpa dikirim.",
                    "Baca ulang setelah tenang, pilih yang benar-benar ingin disampaikan."));

    private final IComfortItemRepository items;
    private final IJournalEntryRepository entries;
    private final IJournalAiService ai;
    private final Clock clock;

    public ComfortBoxUseCase(IComfortItemRepository items, IJournalEntryRepository entries,
                             IJournalAiService ai, Clock clock) {
        this.items = items;
        this.entries = entries;
        this.ai = ai;
        this.clock = clock;
    }

    public List<ComfortItem> list(int userId) {
        return items.findByUser(userId);
    }

    /** Item yang cocok untuk {@code mood}, dengan item khusus mood itu lebih dulu. */
    public List<ComfortItem> forMood(int userId, Mood mood) {
        List<ComfortItem> specific = new ArrayList<>();
        List<ComfortItem> general = new ArrayList<>();
        for (ComfortItem i : items.findByUser(userId)) {
            if (i.getForMood() == null) {
                general.add(i);
            } else if (i.fits(mood)) {
                specific.add(i);
            }
        }
        specific.addAll(general);
        return specific;
    }

    public ComfortItem add(int userId, ComfortKind kind, String title, String content, Mood forMood) {
        String t = title == null ? "" : title.trim();
        String c = content == null ? "" : content.trim();
        if (t.isEmpty() || t.length() > MAX_TITLE) {
            throw new ValidationException("Judul wajib diisi (maksimal " + MAX_TITLE + " karakter).");
        }
        if (c.length() > MAX_CONTENT) {
            throw new ValidationException("Isi maksimal " + MAX_CONTENT + " karakter.");
        }
        if (items.findByUser(userId).size() >= MAX_ITEMS) {
            throw new ValidationException("Kotak P3K penuh (maksimal " + MAX_ITEMS + " item). Hapus beberapa dulu.");
        }
        ComfortItem item = new ComfortItem();
        item.setUserId(userId);
        item.setKind(kind == null ? ComfortKind.OTHER : kind);
        item.setTitle(t);
        item.setContent(c);
        item.setForMood(forMood);
        item.setCreatedAt(LocalDateTime.now(clock));
        return items.save(item);
    }

    public void delete(int userId, int itemId) {
        ComfortItem item = items.findById(itemId).filter(i -> i.getUserId() == userId)
                .orElseThrow(() -> new EntityNotFoundException("Item tidak ditemukan."));
        items.deleteById(item.getId());
    }

    /** Menyimpan jurnal yang bernada baik sebagai kenangan di Kotak P3K. */
    public ComfortItem saveEntryAsMemory(int userId, int entryId) {
        JournalEntry e = entries.findById(entryId).filter(x -> x.getUserId() == userId)
                .orElseThrow(() -> new EntityNotFoundException("Jurnal tidak ditemukan."));
        String text = e.getContent().replaceAll("\\s+", " ").trim();
        if (text.length() > MAX_CONTENT) {
            text = text.substring(0, MAX_CONTENT - 1) + "…";
        }
        String title = e.getTitle().length() > MAX_TITLE ? e.getTitle().substring(0, MAX_TITLE) : e.getTitle();
        return add(userId, ComfortKind.MEMORY, title, text, null);
    }

    /** Teknik pertolongan pertama untuk suasana hati tertentu. */
    public List<Technique> techniques(Mood mood) {
        Mood m = mood == null ? Mood.NEUTRAL : mood;
        return switch (m) {
            case ANXIOUS -> List.of(BOX_BREATHING, GROUNDING, WATER_STRETCH);
            case SAD -> List.of(REACH_OUT, GRATITUDE, WALK);
            case ANGRY -> List.of(CHOOSE_PAUSE, BOX_BREATHING, WALK);
            case HAPPY -> List.of(GRATITUDE, REACH_OUT);
            case CALM -> List.of(GRATITUDE, BOX_BREATHING);
            case NEUTRAL -> List.of(WALK, GRATITUDE, WATER_STRETCH);
        };
    }

    /** Pesan penghiburan pribadi dari AI, memakai cuplikan jurnal terbaru sebagai konteks. */
    public ComfortNote comfortNote(int userId, Mood feeling, String situation) {
        if (feeling == null) {
            throw new ValidationException("Pilih perasaanmu dulu.");
        }
        String s = situation == null ? "" : situation.trim();
        if (s.length() > 500) {
            throw new ValidationException("Cerita singkat maksimal 500 karakter.");
        }
        List<String> recent = new ArrayList<>();
        for (JournalEntry e : entries.search(new JournalQuery(userId, null, null, null, null, null, null, true,
                NOTE_EXCERPTS, 0))) {
            String text = e.getContent().replaceAll("\\s+", " ").trim();
            recent.add(text.length() > EXCERPT_LENGTH ? text.substring(0, EXCERPT_LENGTH) : text);
        }
        return ai.comfort(feeling, s, recent);
    }
}

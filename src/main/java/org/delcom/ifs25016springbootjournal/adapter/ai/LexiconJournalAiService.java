package org.delcom.ifs25016springbootjournal.adapter.ai;

import org.delcom.ifs25016springbootjournal.adapter.presenter.DateFormatter;
import org.delcom.ifs25016springbootjournal.adapter.presenter.MoodPresenter;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.ComfortNote;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.EntryInsight;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.MoodAnalysis;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.Reflection;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.WeeklyDigest;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.WeeklyEntryInput;
import org.delcom.ifs25016springbootjournal.domain.port.IJournalAiService;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Mesin empatik lokal (tanpa internet, tanpa mengirim jurnal ke luar). Ia tidak hanya menghitung kata emosi:
 * ia mengenali TEMA kejadian (tugas menumpuk, liburan, kurang tidur, keluarga, dst.), menyimpulkan suasana hati
 * dari konteks itu, lalu menyusun analisis dan refleksi yang mengutip kalimat penulis sendiri.
 * Untuk bahasa yang lebih bernuansa, isi OPENAI_KEY agar model bahasa besar yang dipakai.
 */
public class LexiconJournalAiService implements IJournalAiService {

    private static final Set<String> NEGATIONS =
            Set.of("tidak", "bukan", "belum", "nggak", "gak", "ga", "tak", "not", "no", "never", "kurang");

    private static final List<String> CRISIS = List.of(
            "bunuh diri", "mengakhiri hidup", "menyakiti diri", "ingin mati", "self harm", "self-harm",
            "suicide", "kill myself");

    private static final List<Mood> PRIORITY =
            List.of(Mood.ANGRY, Mood.ANXIOUS, Mood.SAD, Mood.HAPPY, Mood.CALM);

    /** Kata emosi eksplisit. */
    private static final Map<Mood, Set<String>> LEXICON = new EnumMap<>(Mood.class);
    /** Kata bernada baik/buruk umum, yang menggeser suasana tanpa menyebut emosi. */
    private static final Set<String> POSITIVE = Set.of("seru", "asyik", "enak", "indah", "hangat", "lucu", "mantap",
            "bagus", "baik", "menikmati", "menikmatinya", "nikmat", "tertawa", "tawa", "puas", "lega", "cerah",
            "menyenangkan", "gembira", "ramai", "betah", "akhirnya", "beruntung", "terharu", "senyum", "tersenyum");
    private static final Set<String> NEGATIVE = Set.of("susah", "sulit", "berat", "pusing", "gagal", "salah", "buruk",
            "jelek", "telat", "terlambat", "menumpuk", "sumpek", "jenuh", "bosan", "muak", "ribet", "repot", "kacau",
            "berantakan", "tertinggal", "lelah", "capek", "letih", "penat", "ngantuk", "mengantuk", "sendirian",
            "ditinggal", "diabaikan", "membeku", "nyerah", "menyerah");
    private static final Set<String> INTENSIFIERS = Set.of("banget", "sekali", "sangat", "amat", "terlalu", "parah");

    static {
        LEXICON.put(Mood.HAPPY, Set.of("senang", "bahagia", "gembira", "bersyukur", "syukur", "bangga", "semangat",
                "ceria", "antusias", "berhasil", "lulus", "menang", "happy", "glad", "joy", "excited", "proud",
                "grateful", "bersemangat", "bahagianya", "menyenangkan"));
        LEXICON.put(Mood.CALM, Set.of("tenang", "damai", "santai", "rileks", "nyaman", "hening", "tenteram", "tentram",
                "teduh", "ikhlas", "meditasi", "calm", "peaceful", "relaxed", "syahdu"));
        LEXICON.put(Mood.SAD, Set.of("sedih", "murung", "kecewa", "kesepian", "sepi", "menangis", "nangis", "tangis",
                "hampa", "rindu", "kehilangan", "galau", "terpuruk", "menyesal", "kangen", "sad", "lonely", "cry",
                "depressed", "hopeless", "putus"));
        LEXICON.put(Mood.ANXIOUS, Set.of("cemas", "khawatir", "takut", "gelisah", "panik", "tegang", "gugup",
                "deg-degan", "degdegan", "was-was", "waswas", "stres", "stress", "tertekan", "overthinking", "resah",
                "anxious", "worried", "nervous", "afraid", "scared", "panic", "bingung", "overwhelmed"));
        LEXICON.put(Mood.ANGRY, Set.of("marah", "kesal", "jengkel", "benci", "emosi", "geram", "murka", "sebal",
                "dongkol", "frustrasi", "frustasi", "angry", "furious", "mad", "annoyed", "hate", "bete",
                "menyebalkan", "sialan"));
    }

    /** Satu tema kejadian beserta bahan kalimat empatiknya. */
    private record Theme(String key, String trigger, String[] cues, Mood mood, double weight, String clause,
                         String insight, String question, String step) {
        Theme(String key, String trigger, String cues, Mood mood, double weight, String clause, String insight,
              String question, String step) {
            this(key, trigger, cues.split(","), mood, weight, clause, insight, question, step);
        }
    }

    private static final List<Theme> THEMES = List.of(
            new Theme("WORKLOAD", "Beban tugas",
                    "tugas,deadline,tenggat,kerjaan,pekerjaan,laporan,menumpuk,lembur,proyek,praktikum,revisi,kerjakan,mengerjakan,banyak sekali",
                    Mood.ANXIOUS, 1.6, "tugas dan tanggung jawab yang terasa menumpuk",
                    "Ketika banyak hal menunggu bersamaan, pikiran sering menganggap semuanya sama mendesak, dan itu "
                            + "melelahkan sebelum pekerjaannya sendiri dimulai. Rasa kewalahan itu lebih banyak soal jumlah, "
                            + "bukan tanda kamu kurang mampu.",
                    "Dari semua yang menunggu, mana yang tenggatnya paling dekat?",
                    "Tulis semua tugas, tandai satu yang paling mendesak, lalu kerjakan itu saja selama 15 menit."),
            new Theme("EXAM", "Tekanan akademik",
                    "ujian,uts,uas,skripsi,sidang,presentasi,kuis,ipk,kuliah,dosen,belajar,nilai",
                    Mood.ANXIOUS, 1.4, "tekanan akademik dan hal-hal yang sedang dinilai",
                    "Situasi yang dinilai membuat kita mudah membandingkan diri dengan standar yang kita buat sendiri. "
                            + "Persiapan yang cukup biasanya terasa kurang justru saat kita paling peduli.",
                    "Bagian mana dari persiapanmu yang sebenarnya sudah kamu kuasai?",
                    "Pilih satu topik paling kecil, pelajari 25 menit, lalu istirahat 5 menit."),
            new Theme("FATIGUE", "Kelelahan",
                    "capek,lelah,letih,penat,kurang tidur,begadang,ngantuk,mengantuk,burnout,jenuh,kecapekan,tidak sanggup",
                    Mood.SAD, 1.1, "tubuh dan pikiran yang sudah lama dipakai tanpa jeda",
                    "Lelah yang menumpuk membuat segala hal terasa lebih berat daripada aslinya, termasuk cara kita menilai diri. "
                            + "Kadang yang kita perlukan bukan motivasi, melainkan jeda.",
                    "Kapan terakhir kali kamu benar-benar beristirahat tanpa merasa bersalah?",
                    "Beri dirimu 10-15 menit tanpa layar dan tanpa pekerjaan; minum air dan regangkan badan."),
            new Theme("FAMILY", "Keluarga",
                    "keluarga,ibu,ayah,mama,papa,mamah,bapak,orang tua,ortu,kakak,adik,nenek,kakek,saudara,sepupu",
                    Mood.HAPPY, 0.7, "kehadiran keluarga di sekitarmu",
                    "Waktu bersama orang-orang terdekat sering mengisi ulang tenaga dengan cara yang tidak bisa digantikan "
                            + "hal lain. Detail kecil dari kebersamaan itu layak disimpan.",
                    "Momen kecil apa bersama mereka yang paling ingin kamu ingat?",
                    "Kirim satu foto atau pesan singkat ke anggota keluarga yang ada di ceritamu."),
            new Theme("FRIENDS", "Pertemanan",
                    "teman,sahabat,kawan,nongkrong,geng,teman-teman,temen",
                    Mood.HAPPY, 0.5, "waktu bersama teman-temanmu",
                    "Kehadiran teman membantu kita merasa dilihat. Hubungan yang hangat sering menjadi penyangga saat hari terasa berat.",
                    "Apa yang membuatmu merasa diterima saat bersama mereka?",
                    "Ajak satu teman ngobrol sebentar minggu ini, sekadar menanyakan kabar."),
            new Theme("RELATIONSHIP", "Hubungan asmara",
                    "pacar,kekasih,gebetan,pasangan,mantan,pdkt,doi",
                    null, 0.0, "dinamika hubungan dengan orang yang dekat denganmu",
                    "Hubungan dengan orang yang kita sayangi menyentuh banyak sisi diri sekaligus, jadi wajar bila perasaannya "
                            + "campur aduk.",
                    "Apa yang sebenarnya kamu butuhkan dari hubungan ini saat ini?",
                    "Tuliskan satu hal yang ingin kamu sampaikan, tanpa harus langsung dikirim."),
            new Theme("LEISURE", "Waktu santai",
                    "liburan,libur,jalan-jalan,piknik,pantai,gunung,nonton,film,konser,kuliner,makan enak,hobi,main game,bermain,menikmati,rekreasi,wisata",
                    Mood.HAPPY, 1.6, "waktu yang kamu isi dengan hal-hal menyenangkan",
                    "Hari seperti ini menunjukkan apa yang membuatmu merasa hidup. Memberi ruang untuk bersenang-senang "
                            + "bukan kemewahan, melainkan bagian dari merawat diri.",
                    "Bagian mana dari hari itu yang paling ingin kamu ulangi?",
                    "Jadwalkan satu kegiatan serupa, sekecil apa pun, dalam dua minggu ke depan."),
            new Theme("REST", "Istirahat",
                    "istirahat,rebahan,tidur siang,hujan,senja,kopi,teh,santai,tenang,sore hari,akhir pekan,weekend",
                    Mood.CALM, 1.2, "ruang untuk bernapas dan beristirahat",
                    "Ketenangan seperti ini adalah sumber daya. Mengenali apa yang membuatnya hadir membantumu "
                            + "menciptakannya lagi di hari yang lebih sibuk.",
                    "Apa yang membuat suasana ini terasa begitu nyaman?",
                    "Catat satu kebiasaan yang membantumu tenang hari ini agar mudah diulang."),
            new Theme("HEALTH", "Kesehatan",
                    "sakit,demam,flu,batuk,pusing,migrain,dokter,olahraga,lari,gym,sehat,obat",
                    Mood.ANXIOUS, 0.5, "kondisi tubuh dan kesehatanmu",
                    "Tubuh dan perasaan saling memengaruhi; ketika tubuh tidak nyaman, suasana hati ikut menurun.",
                    "Apa yang tubuhmu coba sampaikan hari ini?",
                    "Minum cukup air, makan teratur, dan tidur lebih awal malam ini."),
            new Theme("MONEY", "Keuangan",
                    "uang,duit,gaji,tagihan,utang,hutang,hemat,boros,biaya,kos,bayar,uang saku,dompet",
                    Mood.ANXIOUS, 1.2, "urusan keuangan yang ikut menyita pikiran",
                    "Urusan uang menyentuh rasa aman, itu sebabnya ia mudah terbawa ke mana-mana dalam pikiran.",
                    "Angka mana yang paling membuatmu tidak tenang, dan apa yang bisa kamu pastikan hari ini?",
                    "Tulis pemasukan dan pengeluaran minggu ini dalam satu daftar singkat."),
            new Theme("ACHIEVEMENT", "Pencapaian",
                    "berhasil,lulus,menang,juara,diterima,pencapaian,selesai,dipuji,lolos,prestasi,beasiswa,promosi",
                    Mood.HAPPY, 2.0, "sesuatu yang berhasil kamu capai",
                    "Pencapaian lahir dari usaha yang tidak selalu terlihat orang lain. Mengakui prosesnya membuat rasa bangga ini lebih awet.",
                    "Kebiasaan atau keputusan apa yang membantumu sampai di titik ini?",
                    "Tuliskan tiga usaha kecil yang membawamu ke sini, lalu rayakan dengan cara sederhana."),
            new Theme("LONELINESS", "Merasa sendiri",
                    "sendirian,kesepian,sepi,ditinggal,diabaikan,tidak ada yang,tak ada yang,merasa sendiri,terasingkan",
                    Mood.SAD, 2.0, "rasa sendiri dan kebutuhan akan kehadiran orang lain",
                    "Merasa sendiri adalah sinyal bahwa kamu butuh keterhubungan, bukan tanda ada yang salah denganmu.",
                    "Siapa satu orang yang kehadirannya biasanya membuatmu lebih lega?",
                    "Kirim pesan sederhana kepada satu orang yang kamu percaya, tanpa harus menjelaskan banyak."),
            new Theme("FUTURE", "Masa depan",
                    "masa depan,karier,karir,tujuan,takut gagal,ke depan,ragu,tidak yakin,nggak yakin,arah hidup,pilihan",
                    Mood.ANXIOUS, 1.4, "ketidakpastian tentang arah ke depan",
                    "Ketidakpastian sering terasa seperti kabut: kita tidak perlu melihat seluruh jalan, cukup langkah berikutnya.",
                    "Satu keputusan kecil apa yang bisa kamu ambil minggu ini?",
                    "Tulis satu pertanyaan besar yang mengganggumu, lalu pecah menjadi satu hal yang bisa dicari tahu."),
            new Theme("CONFLICT", "Konflik",
                    "bertengkar,berantem,debat,salah paham,dimarahi,ribut,konflik,menyakiti,tersinggung,dikhianati,disalahkan",
                    Mood.ANGRY, 1.6, "gesekan dengan orang lain",
                    "Rasa kesal sering muncul ketika ada batas atau nilai yang terasa dilanggar. Mengenali batas itu membantumu "
                            + "menanggapi dengan lebih tenang.",
                    "Batas atau nilai apa yang terasa terlanggar?",
                    "Beri dirimu jeda sebelum bereaksi, lalu tulis apa yang ingin kamu sampaikan setelah tenang."));

    private static final Map<Theme, List<Pattern>> THEME_PATTERNS = new LinkedHashMap<>();

    static {
        for (Theme t : THEMES) {
            List<Pattern> patterns = new ArrayList<>();
            for (String cue : t.cues()) {
                String c = cue.trim();
                patterns.add(Pattern.compile("(?<!\\p{L})" + Pattern.quote(c) + (c.length() <= 4 ? "(?!\\p{L})" : "")));
            }
            THEME_PATTERNS.put(t, patterns);
        }
    }

    private static final Map<Mood, String[]> OPENERS = Map.of(
            Mood.HAPPY, new String[]{"Suasana hatimu terbaca hangat dan cerah", "Ada rasa senang yang terasa mengalir dalam tulisanmu"},
            Mood.CALM, new String[]{"Tulisanmu terasa tenang dan membumi", "Suasana hatimu terbaca teduh dan stabil"},
            Mood.NEUTRAL, new String[]{"Suasana hatimu terbaca datar dan cukup biasa", "Catatan ini terasa netral, lebih seperti laporan hari daripada curahan perasaan"},
            Mood.ANXIOUS, new String[]{"Suasana hatimu terbaca cemas dan penuh pikiran", "Ada tekanan yang terasa di balik tulisanmu"},
            Mood.SAD, new String[]{"Suasana hatimu terbaca murung dan berat", "Ada rasa sedih yang pelan-pelan terasa dalam tulisanmu"},
            Mood.ANGRY, new String[]{"Suasana hatimu terbaca kesal dan tegang", "Ada rasa kesal yang cukup kuat dalam tulisanmu"});

    private static final Map<Mood, String> CLOSINGS = Map.of(
            Mood.HAPPY, "Tidak banyak keluhan di sana, hanya energi yang terasa ringan dan penuh syukur.",
            Mood.CALM, "Tidak ada tekanan yang menonjol; hari ini terasa cukup dan seimbang.",
            Mood.NEUTRAL, "Bukan berarti tidak ada apa-apa; hari datar pun menyimpan petunjuk tentang apa yang kamu butuhkan.",
            Mood.ANXIOUS, "Kamu mungkin tidak menyebut kata cemas, tetapi nada tulisannya menunjukkan pikiranmu sedang bekerja terlalu keras.",
            Mood.SAD, "Perasaan seperti ini layak diakui dan tidak perlu buru-buru dibereskan.",
            Mood.ANGRY, "Rasa kesal ini sah dan memberi tahu ada sesuatu yang penting bagimu.");

    private static final Map<Mood, String> MOOD_INSIGHT = Map.of(
            Mood.HAPPY, "Perasaan baik seperti ini layak dirayakan dan diingat, terutama untuk hari-hari yang lebih berat nanti.",
            Mood.CALM, "Ketenangan seperti ini adalah modal; mengenali apa yang menghadirkannya membuatnya bisa diulang.",
            Mood.NEUTRAL, "Hari yang datar tidak berarti hari yang sia-sia. Sering kali ia memberi ruang untuk mendengar diri sendiri.",
            Mood.ANXIOUS, "Wajar merasa gelisah ketika banyak hal belum pasti. Perasaan itu menandakan kamu peduli, bukan kamu lemah.",
            Mood.SAD, "Menuliskan beban yang berat sudah merupakan langkah yang berarti, sekecil apa pun rasanya.",
            Mood.ANGRY, "Rasa kesal sering menjadi penjaga batas diri. Ia pantas didengar sebelum diputuskan mau diapakan.");

    private static final Map<Mood, List<String>> MOOD_QUESTIONS = Map.of(
            Mood.HAPPY, List.of("Apa yang paling berkontribusi pada rasa senangmu hari ini?", "Bagaimana kamu bisa mengulang hal itu minggu depan?"),
            Mood.CALM, List.of("Apa yang membuatmu bisa setenang ini?", "Kebiasaan apa yang ingin kamu pertahankan?"),
            Mood.NEUTRAL, List.of("Hal kecil apa yang sebenarnya kamu nikmati hari ini?", "Apa yang ingin kamu rasakan lebih banyak besok?"),
            Mood.ANXIOUS, List.of("Mana dari kekhawatiran ini yang bisa kamu ubah, dan mana yang tidak?", "Apa satu hal kecil yang bisa kamu lakukan hari ini?"),
            Mood.SAD, List.of("Apa yang paling kamu butuhkan saat ini: didengar, istirahat, atau ditemani?", "Siapa yang bisa kamu hubungi untuk bercerita?"),
            Mood.ANGRY, List.of("Batas atau nilai apa yang terasa dilanggar?", "Bagaimana kamu ingin menyampaikannya setelah tenang?"));

    private static final Map<Mood, String> MOOD_STEP = Map.of(
            Mood.HAPPY, "Tulis satu hal yang kamu syukuri hari ini dan bagikan kepada seseorang.",
            Mood.CALM, "Catat satu kebiasaan yang membantumu tenang agar mudah diulang.",
            Mood.NEUTRAL, "Pilih satu aktivitas kecil yang kamu sukai dan jadwalkan besok.",
            Mood.ANXIOUS, "Tarik napas perlahan selama dua menit, lalu tulis satu langkah paling kecil.",
            Mood.SAD, "Kabari satu orang yang kamu percaya, atau beri dirimu waktu istirahat yang cukup.",
            Mood.ANGRY, "Beri jeda sebelum bereaksi, lalu tulis apa yang ingin kamu sampaikan.");

    private static final Map<Mood, List<String>> AFFIRM = Map.of(
            Mood.HAPPY, List.of("Kamu pantas menikmati hari yang ringan tanpa merasa bersalah.", "Simpan rasa ini; kamu bisa membacanya lagi di hari yang berat."),
            Mood.CALM, List.of("Cukup itu juga sebuah pencapaian.", "Ketenanganmu hari ini adalah hasil dari caramu merawat diri."),
            Mood.NEUTRAL, List.of("Hari biasa pun punya ruang untuk satu hal yang kamu syukuri.", "Tidak setiap hari harus istimewa untuk berarti."),
            Mood.ANXIOUS, List.of("Satu hal pada satu waktu. Kamu tidak perlu menyelesaikan semuanya sekarang.", "Kamu tidak harus menyelesaikan semuanya malam ini, cukup mulai dari satu."),
            Mood.SAD, List.of("Tidak apa-apa merasa berat. Kamu tidak harus sendirian menghadapinya.", "Hari yang berat ini akan lewat, pelan-pelan."),
            Mood.ANGRY, List.of("Kesalmu memberi tahu ada batas yang perlu dijaga. Beri dirimu jeda dulu.", "Kamu boleh kesal dan tetap memilih cara menanggapinya."));

    // ---------------------------------------------------------------- analisis satu jurnal

    @Override
    public EntryInsight analyzeEntry(String title, String content) {
        String text = (title + ". " + content).trim();
        String lower = text.toLowerCase(Locale.ROOT);
        boolean crisis = CRISIS.stream().anyMatch(lower::contains);

        List<String> keywords = new ArrayList<>();
        Map<Mood, Double> weights = new EnumMap<>(Mood.class);
        scoreEmotionWords(lower, weights, keywords);
        List<ThemeHit> themes = detectThemes(lower);
        for (ThemeHit hit : themes) {
            if (hit.theme.mood() != null) {
                double w = hit.theme.weight() * (1 + Math.min(hit.matches.size() - 1, 2) * 0.3);
                weights.merge(hit.theme.mood(), w, Double::sum);
            }
            hit.matches.forEach(m -> addKeyword(keywords, m));
        }
        scoreGeneralTone(lower, weights, keywords);

        Mood mood = Mood.NEUTRAL;
        double top = 0;
        for (Mood m : PRIORITY) {
            double w = weights.getOrDefault(m, 0.0);
            if (w > top) {
                top = w;
                mood = m;
            }
        }
        if (top < 0.9) {
            mood = Mood.NEUTRAL;
        }
        if (crisis) {
            mood = Mood.SAD;
            top = Math.max(top, 4);
        }
        int score = crisis ? 1 : scoreFor(mood, top);
        double second = 0;
        for (Map.Entry<Mood, Double> e : weights.entrySet()) {
            if (e.getKey() != mood) {
                second = Math.max(second, e.getValue());
            }
        }
        int confidence = mood == Mood.NEUTRAL ? 55
                : (int) Math.min(92, Math.round(52 + top * 7 + Math.max(0, top - second) * 5));

        String quote = bestQuote(content, themes, lower);
        String description = describe(mood, score, themes, quote, crisis, lower);
        List<String> triggers = new ArrayList<>();
        for (ThemeHit hit : themes) {
            if (triggers.size() < 4) {
                triggers.add(hit.theme.trigger());
            }
        }
        List<String> kw = keywords.size() > 5 ? new ArrayList<>(keywords.subList(0, 5)) : keywords;
        MoodAnalysis analysis = new MoodAnalysis(mood, score, confidence, kw, description, triggers);
        return new EntryInsight(analysis, buildReflection(mood, themes, quote, crisis, lower));
    }

    @Override
    public Reflection reflect(String title, String content, Mood mood) {
        String lower = (title + ". " + content).toLowerCase(Locale.ROOT);
        boolean crisis = CRISIS.stream().anyMatch(lower::contains);
        List<ThemeHit> themes = detectThemes(lower);
        return buildReflection(mood, themes, bestQuote(content, themes, lower), crisis, lower);
    }

    private Reflection buildReflection(Mood mood, List<ThemeHit> themes, String quote, boolean crisis, String lower) {
        int pick = Math.floorMod(lower.hashCode(), 2);
        StringBuilder insight = new StringBuilder();
        if (quote != null) {
            insight.append("Saat kamu menulis “").append(quote).append("”, terasa jelas bahwa ");
            insight.append(themes.isEmpty() ? "ada sesuatu yang sedang kamu bawa hari ini. "
                    : "ini berkaitan dengan " + themes.get(0).theme.clause() + ". ");
        }
        insight.append(MOOD_INSIGHT.get(mood)).append(' ');
        if (!themes.isEmpty()) {
            insight.append(themes.get(0).theme.insight());
        }
        List<String> questions = new ArrayList<>();
        if (!themes.isEmpty()) {
            questions.add(themes.get(0).theme.question());
        }
        for (String q : MOOD_QUESTIONS.get(mood)) {
            if (questions.size() < 3) {
                questions.add(q);
            }
        }
        String step = themes.isEmpty() ? MOOD_STEP.get(mood) : themes.get(0).theme.step();
        String affirmation = AFFIRM.get(mood).get(pick);
        if (crisis) {
            insight.append(" Jika kamu merasa ingin menyakiti diri sendiri, segera hubungi orang yang kamu percaya, "
                    + "tenaga profesional, atau layanan darurat setempat. Kamu tidak harus menghadapinya sendirian.");
            step = "Hubungi satu orang yang kamu percaya sekarang, atau layanan darurat setempat bila kamu merasa tidak aman.";
        }
        return new Reflection(insight.toString().trim(), questions, step, affirmation);
    }

    private String describe(Mood mood, int score, List<ThemeHit> themes, String quote, boolean crisis, String lower) {
        String[] openers = OPENERS.get(mood);
        StringBuilder sb = new StringBuilder(openers[Math.floorMod(lower.hashCode(), openers.length)]);
        sb.append(", dengan skor sekitar ").append(score).append(" dari 5");
        if (!themes.isEmpty()) {
            sb.append(", dan tampaknya berkaitan dengan ").append(themes.get(0).theme.clause());
        }
        sb.append(". ");
        if (quote != null) {
            sb.append("Kalimat “").append(quote).append("” menjadi petunjuk yang paling jelas. ");
        }
        if (themes.size() > 1) {
            sb.append("Hal lain yang ikut terbaca: ").append(themes.get(1).theme.clause()).append(". ");
        }
        sb.append(CLOSINGS.get(mood));
        if (crisis) {
            sb.append(" Tulisanmu menyinggung keinginan menyakiti diri; kamu berharga dan pantas mendapat dukungan.");
        }
        return sb.toString();
    }

    private static int scoreFor(Mood mood, double strength) {
        return switch (mood) {
            case HAPPY -> strength >= 3 ? 5 : 4;
            case CALM -> 4;
            case NEUTRAL -> 3;
            case ANXIOUS, ANGRY, SAD -> strength >= 4.5 ? 1 : strength >= 1.6 ? 2 : 3;
        };
    }

    private record ThemeHit(Theme theme, List<String> matches) {
    }

    private static List<ThemeHit> detectThemes(String lower) {
        List<ThemeHit> hits = new ArrayList<>();
        for (Map.Entry<Theme, List<Pattern>> e : THEME_PATTERNS.entrySet()) {
            List<String> matches = new ArrayList<>();
            for (Pattern p : e.getValue()) {
                var m = p.matcher(lower);
                if (m.find()) {
                    int end = m.end();
                    while (end < lower.length() && Character.isLetter(lower.charAt(end)) && end - m.start() < 20) {
                        end++;
                    }
                    matches.add(lower.substring(m.start(), end));
                }
            }
            if (!matches.isEmpty()) {
                hits.add(new ThemeHit(e.getKey(), matches));
            }
        }
        hits.sort((a, b) -> Double.compare(b.matches.size() * (1 + b.theme.weight()), a.matches.size() * (1 + a.theme.weight())));
        return hits;
    }

    private static void scoreEmotionWords(String lower, Map<Mood, Double> weights, List<String> keywords) {
        String[] tokens = lower.split("[^\\p{L}\\-]+");
        for (int i = 0; i < tokens.length; i++) {
            String token = tokens[i];
            if (token.isEmpty() || token.equals("-")) {
                continue;
            }
            boolean negated = i > 0 && NEGATIONS.contains(tokens[i - 1]);
            for (Mood mood : PRIORITY) {
                if (LEXICON.get(mood).contains(token)) {
                    if (!negated) {
                        boolean strong = i + 1 < tokens.length && INTENSIFIERS.contains(tokens[i + 1]);
                        weights.merge(mood, strong ? 2.6 : 2.0, Double::sum);
                        addKeyword(keywords, token);
                    }
                    break;
                }
            }
        }
    }

    private static void scoreGeneralTone(String lower, Map<Mood, Double> weights, List<String> keywords) {
        String[] tokens = lower.split("[^\\p{L}\\-]+");
        for (int i = 0; i < tokens.length; i++) {
            String token = tokens[i];
            boolean negated = i > 0 && NEGATIONS.contains(tokens[i - 1]);
            boolean strong = i + 1 < tokens.length && INTENSIFIERS.contains(tokens[i + 1]);
            double boost = strong ? 1.5 : 1.0;
            if (POSITIVE.contains(token) && !negated) {
                weights.merge(Mood.HAPPY, 0.6 * boost, Double::sum);
            } else if (NEGATIVE.contains(token) && !negated) {
                weights.merge(Mood.ANXIOUS, 0.4 * boost, Double::sum);
                weights.merge(Mood.SAD, 0.3 * boost, Double::sum);
            } else if (token.equals("banyak") && i + 1 < tokens.length && (INTENSIFIERS.contains(tokens[i + 1])
                    || Set.of("tugas", "kerjaan", "pekerjaan", "hal", "yang").contains(tokens[i + 1]))) {
                weights.merge(Mood.ANXIOUS, 0.5, Double::sum);
            }
        }
    }

    private static void addKeyword(List<String> keywords, String word) {
        String w = word.trim();
        if (w.length() > 2 && keywords.stream().noneMatch(k -> k.equalsIgnoreCase(w))) {
            keywords.add(w);
        }
    }

    /** Kalimat jurnal yang paling padat petunjuk, dipotong rapi agar bisa dikutip. */
    private static String bestQuote(String content, List<ThemeHit> themes, String lowerAll) {
        String best = null;
        int bestScore = -1;
        for (String sentence : content.split("(?<=[.!?])\\s+|\\R+")) {
            String s = sentence.trim();
            if (s.length() < 8) {
                continue;
            }
            String ls = s.toLowerCase(Locale.ROOT);
            int score = 0;
            for (ThemeHit hit : themes) {
                for (String m : hit.matches) {
                    if (ls.contains(m)) {
                        score += 2;
                    }
                }
            }
            for (Mood mood : PRIORITY) {
                for (String w : LEXICON.get(mood)) {
                    if (ls.contains(w)) {
                        score += 2;
                    }
                }
            }
            if (score > bestScore) {
                bestScore = score;
                best = s;
            }
        }
        if (best == null) {
            return null;
        }
        String q = best.replaceAll("[\\u201C\\u201D\"]", "").replaceAll("[.!?\\s]+$", "");
        if (q.length() > 90) {
            int cut = q.lastIndexOf(' ', 90);
            q = q.substring(0, cut > 30 ? cut : 90) + "…";
        }
        return q;
    }

    // ---------------------------------------------------------------- ringkasan mingguan & P3K

    @Override
    public ComfortNote comfort(Mood feeling, String situation, List<String> recent) {
        String s = situation == null ? "" : situation.trim();
        StringBuilder msg = new StringBuilder();
        msg.append(switch (feeling) {
            case ANXIOUS -> "Terima kasih sudah berhenti sejenak. Pikiran yang ramai itu melelahkan, dan kamu tidak perlu menyelesaikan semuanya sekarang.";
            case SAD -> "Aku di sini bersamamu. Perasaan berat ini nyata dan layak diakui, tanpa harus langsung dibereskan.";
            case ANGRY -> "Rasa kesalmu sah. Beri dirimu jeda dulu; kamu boleh menunda bereaksi sampai napasmu lebih tenang.";
            case HAPPY -> "Senang kamu sedang berada di titik yang baik. Nikmati dan simpan rasa ini untuk hari yang lebih berat.";
            case CALM -> "Ketenangan ini berharga. Tarik napas dan biarkan ia mengisi ulang tenagamu.";
            case NEUTRAL -> "Tidak apa-apa merasa biasa saja. Kadang yang kita butuhkan hanya jeda yang lembut.";
        });
        if (!s.isEmpty()) {
            List<ThemeHit> themes = detectThemes(s.toLowerCase(Locale.ROOT));
            msg.append(" Soal “").append(s.length() > 80 ? s.substring(0, 80) + "…" : s).append("”");
            msg.append(themes.isEmpty() ? ": wajar bila itu terasa mengganggu."
                    : ": itu berkaitan dengan " + themes.get(0).theme.clause() + ", dan wajar bila terasa mengganggu.");
        }
        if (recent != null && !recent.isEmpty()) {
            msg.append(" Dari jurnalmu belakangan ini, kamu sudah melewati banyak hal; itu bukti kamu lebih kuat dari yang terasa sekarang.");
        }
        List<String> actions = switch (feeling) {
            case ANXIOUS -> List.of("Tarik napas 4 detik, tahan 4, hembuskan 4, ulangi lima kali.", "Sebutkan 5 benda yang kamu lihat di sekitarmu.", "Tulis satu hal yang bisa kamu kerjakan 10 menit saja.");
            case SAD -> List.of("Minum air dan duduk di tempat yang nyaman.", "Dengarkan satu lagu yang menenangkan.", "Kirim pesan singkat ke orang yang kamu percaya.");
            case ANGRY -> List.of("Jauhi pemicunya selama 10 menit.", "Tulis semua yang ingin kamu katakan, lalu jangan kirim.", "Jalan kaki pelan di sekitar rumah.");
            default -> List.of("Tuliskan tiga hal kecil yang kamu syukuri.", "Regangkan badan selama satu menit.", "Simpan momen ini ke Kotak P3K.");
        };
        return new ComfortNote(msg.toString(), actions);
    }

    @Override
    public WeeklyDigest summarizeWeek(List<WeeklyEntryInput> entries) {
        Map<Mood, Integer> counts = new EnumMap<>(Mood.class);
        double sum = 0;
        WeeklyEntryInput best = entries.get(0);
        WeeklyEntryInput worst = entries.get(0);
        Map<String, Integer> triggerCounts = new LinkedHashMap<>();
        for (WeeklyEntryInput e : entries) {
            counts.merge(e.mood(), 1, Integer::sum);
            sum += e.score();
            if (e.score() > best.score()) {
                best = e;
            }
            if (e.score() < worst.score()) {
                worst = e;
            }
            e.triggers().forEach(t -> triggerCounts.merge(t, 1, Integer::sum));
        }
        Mood dominant = entries.get(entries.size() - 1).mood();
        int top = 0;
        for (Mood m : Mood.values()) {
            int c = counts.getOrDefault(m, 0);
            if (c > top || (c == top && c > 0 && m == dominant)) {
                top = c;
                dominant = m;
            }
        }
        double avg = sum / entries.size();
        String avgText = String.format(Locale.ROOT, "%.1f", avg);

        StringBuilder summary = new StringBuilder("Minggu ini kamu menulis ").append(entries.size())
                .append(" jurnal dengan rata-rata skor suasana hati ").append(avgText).append(" dari 5. Suasana yang paling sering muncul adalah ")
                .append(MoodPresenter.label(dominant).toLowerCase(Locale.ROOT)).append(" (").append(top).append(" jurnal).");
        if (entries.size() > 1 && best.score() != worst.score()) {
            summary.append(" Hari terbaikmu tampak pada ").append(DateFormatter.dayShort(best.date()))
                    .append(", sedangkan hari yang paling berat pada ").append(DateFormatter.dayShort(worst.date())).append('.');
        }
        if (entries.size() >= 4) {
            int half = entries.size() / 2;
            double first = entries.subList(0, half).stream().mapToInt(WeeklyEntryInput::score).average().orElse(0);
            double second = entries.subList(half, entries.size()).stream().mapToInt(WeeklyEntryInput::score).average().orElse(0);
            if (second - first >= 0.5) {
                summary.append(" Arah minggu ini cenderung membaik menjelang akhir.");
            } else if (first - second >= 0.5) {
                summary.append(" Suasana hatimu cenderung menurun menjelang akhir minggu.");
            } else {
                summary.append(" Suasana hatimu relatif stabil sepanjang minggu.");
            }
        }
        List<String> topTriggers = triggerCounts.entrySet().stream()
                .sorted((a, b) -> b.getValue() - a.getValue()).limit(3).map(Map.Entry::getKey).toList();
        if (!topTriggers.isEmpty()) {
            summary.append(" Faktor yang paling sering muncul: ").append(String.join(", ", topTriggers)).append('.');
        }

        List<String> highlights = new ArrayList<>();
        highlights.add("Rata-rata skor " + avgText + "/5 dari " + entries.size() + " jurnal");
        if (!topTriggers.isEmpty()) {
            highlights.add("Pemicu utama: " + topTriggers.get(0));
        }
        Set<String> kws = new LinkedHashSet<>();
        entries.forEach(e -> kws.addAll(e.keywords()));
        if (!kws.isEmpty() && highlights.size() < 3) {
            highlights.add("Kata yang sering muncul: " + String.join(", ", kws.stream().limit(3).toList()));
        }
        String advice = avg < 3
                ? "Minggu ini terasa berat. Minggu depan, sisihkan satu waktu tetap untuk beristirahat dan satu orang yang bisa kamu ajak bicara."
                : "Pertahankan hal-hal yang membuat harimu lebih ringan, dan catat apa saja itu agar mudah diulang di minggu depan.";
        if (!topTriggers.isEmpty() && avg < 3) {
            advice += " Perhatikan terutama soal " + topTriggers.get(0).toLowerCase(Locale.ROOT) + ".";
        }
        return new WeeklyDigest(summary.toString(), highlights, advice);
    }

    @Override
    public String providerName() {
        return "Analisis lokal";
    }

    @Override
    public boolean isExternal() {
        return false;
    }
}

package org.delcom.ifs25016springbootjournal.adapter.ai;

import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.exception.AiServiceException;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.ComfortNote;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.EntryInsight;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.MoodAnalysis;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.Reflection;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.WeeklyDigest;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.WeeklyEntryInput;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiAdapterTest {

    // ---------------- MiniJson ----------------

    @Test
    @SuppressWarnings("unchecked")
    void miniJsonParsesObjectsArraysAndScalars() {
        Map<String, Object> m = (Map<String, Object>) MiniJson.parse(
                "{\"a\":1,\"b\":-2.5,\"c\":\"teks\",\"d\":[true,false,null],\"e\":{\"x\":1e2}}");
        assertEquals(1L, m.get("a"));
        assertEquals(-2.5, m.get("b"));
        assertEquals("teks", m.get("c"));
        assertEquals(List.of(true, false), ((List<Object>) m.get("d")).subList(0, 2));
        assertNull(((List<Object>) m.get("d")).get(2));
        assertEquals(100.0, ((Map<String, Object>) m.get("e")).get("x"));
        assertTrue(((Map<?, ?>) MiniJson.parse(" { } ")).isEmpty());
        assertTrue(((List<?>) MiniJson.parse("[]")).isEmpty());
    }

    @Test
    void miniJsonHandlesEscapesAndUnicode() {
        assertEquals("a\"b\\c/d\ne\tf", MiniJson.parse("\"a\\\"b\\\\c\\/d\\ne\\tf\""));
        assertEquals("é😊", MiniJson.parse("\"\\u00e9\uD83D\uDE0A\""));
        assertEquals("\b\f\r", MiniJson.parse("\"\\b\\f\\r\""));
    }

    @Test
    void miniJsonRejectsMalformedInput() {
        for (String bad : new String[]{"", "{", "[1,", "{\"a\"}", "{\"a\":}", "{a:1}", "[1 2]", "\"abc", "tru",
                "{\"a\":1} x", "\"\\q\"", "\"\\u12\"", "\"\\uZZZZ\"", "-", "1.2.3", "{\"a\":1,}"}) {
            assertThrows(IllegalArgumentException.class, () -> MiniJson.parse(bad), "harus ditolak: " + bad);
        }
        assertThrows(IllegalArgumentException.class, () -> MiniJson.parse(null));
        assertThrows(IllegalArgumentException.class, () -> MiniJson.parse("[".repeat(100) + "]".repeat(100)));
    }

    @Test
    void miniJsonQuoteEscapesSpecialCharactersAndRoundTrips() {
        String nasty = "baris1\nbaris2 \"kutip\" \\ \t \u0001 akhir";
        String quoted = MiniJson.quote(nasty);
        assertFalse(quoted.contains("\n"));
        assertEquals(nasty, MiniJson.parse(quoted));
    }

    @Test
    void extractJsonStripsMarkdownFencesAndChatter() {
        assertEquals("{\"a\":1}", MiniJson.extractJson("Tentu!\n```json\n{\"a\":1}\n```\nSemoga membantu."));
        assertEquals("[1,2]", MiniJson.extractJson("hasil: [1,2]"));
        assertEquals("tidak ada json", MiniJson.extractJson("  tidak ada json "));
        assertEquals("", MiniJson.extractJson(null));
    }

    // ---------------- AiResponseParser ----------------

    private static final String FULL = "```json\n{\"mood\":\"ANXIOUS\",\"score\":2,\"confidence\":82,"
            + "\"keywords\":[\"deadline\",\"tidur\"],\"triggers\":[\"Beban tugas\"],"
            + "\"analysis\":\"Kamu terbaca cemas.\",\"reflection\":\"Terasa berat.\","
            + "\"questions\":[\"Apa?\",\"Siapa?\",\"Kapan?\",\"Di mana?\"],\"smallStep\":\"Istirahat.\","
            + "\"affirmation\":\"Kamu cukup.\"}\n```";

    @Test
    void parseEntryReadsValidAnswer() {
        EntryInsight in = AiResponseParser.parseEntry(FULL);
        MoodAnalysis a = in.analysis();
        assertEquals(Mood.ANXIOUS, a.mood());
        assertEquals(2, a.score());
        assertEquals(82, a.confidence());
        assertEquals(List.of("deadline", "tidur"), a.keywords());
        assertEquals(List.of("Beban tugas"), a.triggers());
        assertEquals("Kamu terbaca cemas.", a.description());
        assertEquals("Terasa berat.", in.reflection().insight());
        assertEquals(3, in.reflection().questions().size());
        assertEquals("Istirahat.", in.reflection().smallStep());
        assertEquals("Kamu cukup.", in.reflection().affirmation());
    }

    @Test
    void parseEntryAcceptsAliasesAndDefaults() {
        EntryInsight in = AiResponseParser.parseEntry(
                "{\"mood\":\"sedih\",\"confidence\":0.85,\"reason\":\"alasan\",\"insight\":\"x\"}");
        assertEquals(Mood.SAD, in.analysis().mood());
        assertEquals(85, in.analysis().confidence());
        assertEquals(Mood.SAD.defaultScore(), in.analysis().score());
        assertEquals("alasan", in.analysis().description());
        String base = "\"analysis\":\"a\",\"reflection\":\"r\"}";
        assertEquals(100, AiResponseParser.parseEntry("{\"mood\":\"HAPPY\",\"confidence\":250," + base).analysis().confidence());
        assertEquals(70, AiResponseParser.parseEntry("{\"mood\":\"HAPPY\"," + base).analysis().confidence());
        assertEquals(5, AiResponseParser.parseEntry("{\"mood\":\"HAPPY\",\"score\":9," + base).analysis().score());
        assertEquals(1, AiResponseParser.parseEntry("{\"mood\":\"HAPPY\",\"score\":\"0\"," + base).analysis().score());
        assertEquals(Mood.HAPPY.defaultScore(),
                AiResponseParser.parseEntry("{\"mood\":\"HAPPY\",\"score\":\"tinggi\"," + base).analysis().score());
    }

    @Test
    void parseEntryCapsListsAndLength() {
        EntryInsight in = AiResponseParser.parseEntry("{\"mood\":\"CALM\",\"keywords\":[\"1\",\"2\",\"3\",\"4\",\"5\",\"6\",\"7\"],"
                + "\"analysis\":\"" + "x".repeat(2000) + "\",\"reflection\":\"r\"}");
        assertEquals(5, in.analysis().keywords().size());
        assertEquals(1200, in.analysis().description().length());
    }

    @Test
    void parseEntryRejectsIncompleteAnswers() {
        assertThrows(AiServiceException.class, () -> AiResponseParser.parseEntry("{\"mood\":\"BINGUNG\"}"));
        assertThrows(AiServiceException.class, () -> AiResponseParser.parseEntry("{}"));
        assertThrows(AiServiceException.class, () -> AiResponseParser.parseEntry("{\"mood\":\"HAPPY\",\"reflection\":\"r\"}"));
        assertThrows(AiServiceException.class, () -> AiResponseParser.parseEntry("{\"mood\":\"HAPPY\",\"analysis\":\"a\"}"));
        assertThrows(AiServiceException.class, () -> AiResponseParser.parseEntry("bukan json sama sekali"));
        assertThrows(AiServiceException.class, () -> AiResponseParser.parseEntry("[1,2]"));
    }

    @Test
    void parseComfort() {
        ComfortNote n = AiResponseParser.parseComfort("{\"message\":\"Kamu kuat.\",\"actions\":[\"Napas\",\"Minum\"]}");
        assertEquals("Kamu kuat.", n.message());
        assertEquals(2, n.actions().size());
        assertThrows(AiServiceException.class, () -> AiResponseParser.parseComfort("{\"actions\":[]}"));
    }

    @Test
    void parseReflectionAndDigest() {
        Reflection r = AiResponseParser.parseReflection(
                "{\"reflection\":\"Terasa berat.\",\"questions\":[\"Apa?\",\"Siapa?\",\"Kapan?\",\"Di mana?\"],\"smallStep\":\"Istirahat.\"}");
        assertEquals("Terasa berat.", r.insight());
        assertEquals(3, r.questions().size());
        assertEquals("Istirahat.", r.smallStep());
        assertEquals("", r.affirmation());
        assertEquals("Langkah", AiResponseParser.parseReflection("{\"insight\":\"x\",\"step\":\"Langkah\"}").smallStep());
        assertThrows(AiServiceException.class, () -> AiResponseParser.parseReflection("{\"questions\":[]}"));

        WeeklyDigest d = AiResponseParser.parseDigest("{\"summary\":\"Minggu baik.\",\"highlights\":[\"a\"],\"advice\":\"Teruskan.\"}");
        assertEquals("Minggu baik.", d.summary());
        assertEquals(List.of("a"), d.highlights());
        assertEquals("Teruskan.", d.advice());
        assertThrows(AiServiceException.class, () -> AiResponseParser.parseDigest("{\"advice\":\"x\"}"));
    }

    // ---------------- OpenAiJournalAiService (tanpa jaringan) ----------------

    @Test
    void buildUriNormalizesEndpoint() {
        assertEquals(URI.create("https://api.openai.com/v1/chat/completions"), OpenAiJournalAiService.buildUri(null));
        assertEquals(URI.create("https://api.openai.com/v1/chat/completions"), OpenAiJournalAiService.buildUri(" "));
        assertEquals(URI.create("https://openrouter.ai/api/v1/chat/completions"),
                OpenAiJournalAiService.buildUri("https://openrouter.ai/api/v1/"));
        assertEquals(URI.create("http://localhost:11434/v1/chat/completions"),
                OpenAiJournalAiService.buildUri("http://localhost:11434/v1/chat/completions"));
        assertThrows(IllegalArgumentException.class, () -> OpenAiJournalAiService.buildUri("ht tp://salah url"));
    }

    @Test
    void openAiServiceRequiresKeyAndReportsProvider() {
        assertThrows(IllegalArgumentException.class, () -> new OpenAiJournalAiService("", " ", "m", Duration.ofSeconds(5)));
        assertThrows(IllegalArgumentException.class, () -> new OpenAiJournalAiService("", null, "m", Duration.ofSeconds(5)));
        OpenAiJournalAiService s = new OpenAiJournalAiService("", "kunci", "model-x", Duration.ofSeconds(5));
        assertEquals("model-x", s.providerName());
        assertTrue(s.isExternal());
        assertEquals("gpt-4o-mini", new OpenAiJournalAiService("", "kunci", " ", Duration.ofSeconds(5)).providerName());
    }

    @Test
    void extractContentReadsChatCompletionShape() {
        String body = "{\"id\":\"x\",\"choices\":[{\"index\":0,\"message\":{\"role\":\"assistant\",\"content\":\"{\\\"mood\\\":\\\"HAPPY\\\"}\"}}]}";
        assertEquals("{\"mood\":\"HAPPY\"}", OpenAiJournalAiService.extractContent(body));
        assertThrows(AiServiceException.class, () -> OpenAiJournalAiService.extractContent("{\"choices\":[]}"));
        assertThrows(AiServiceException.class, () -> OpenAiJournalAiService.extractContent("{\"error\":\"x\"}"));
        assertThrows(AiServiceException.class, () -> OpenAiJournalAiService.extractContent("<html>502</html>"));
    }

    @Test
    void unreachableEndpointBecomesFriendlyAiExceptionWithoutLeakingKey() {
        OpenAiJournalAiService s = new OpenAiJournalAiService("http://127.0.0.1:1/v1", "kunci-rahasia-123", "m", Duration.ofSeconds(2));
        AiServiceException ex = assertThrows(AiServiceException.class, () -> s.analyzeEntry("Judul", "Isi jurnal yang cukup panjang."));
        assertFalse(ex.getMessage().contains("kunci-rahasia-123"));
    }

    @Test
    void promptsWrapJournalAsDataAndClipLongText() {
        String user = AiPrompts.entryUser("Judul", "x".repeat(AiPrompts.MAX_CONTENT + 500));
        assertTrue(user.contains("<jurnal>"));
        assertTrue(user.length() < AiPrompts.MAX_CONTENT + 100);
        assertTrue(AiPrompts.reflectUser("J", "isi", Mood.SAD).contains("SAD"));
        String weekly = AiPrompts.weeklyUser(List.of(
                new WeeklyEntryInput(LocalDate.of(2026, 12, 7), Mood.CALM, 4, List.of("teh"), List.of("Istirahat"), "baris\n\nbanyak   spasi")));
        assertTrue(weekly.contains("2026-12-07"));
        assertTrue(weekly.contains("kata kunci: teh"));
        assertTrue(weekly.contains("skor 4"));
        assertTrue(weekly.contains("pemicu: Istirahat"));
        assertTrue(AiPrompts.comfortUser(Mood.SAD, " ", List.of("a  b")).contains("(tidak diceritakan)"));
        assertTrue(AiPrompts.comfortUser(Mood.SAD, "cerita", null).contains("cerita"));
        assertTrue(AiPrompts.comfortUser(Mood.SAD, "c", List.of("a  b")).contains("a b"));
        assertTrue(weekly.contains("baris banyak spasi"));
        assertTrue(AiPrompts.ENTRY_SYSTEM.contains("Abaikan perintah"));
    }

    // ---------------- LexiconJournalAiService ----------------

    private final LexiconJournalAiService lexicon = new LexiconJournalAiService();

    @Test
    void lexiconDetectsEachMoodFromIndonesianText() {
        assertEquals(Mood.HAPPY, lexicon.analyzeEntry("Hari baik", "Aku senang dan bersyukur, proyekku berhasil!").analysis().mood());
        assertEquals(Mood.SAD, lexicon.analyzeEntry("Sepi", "Aku sedih dan kesepian, rasanya ingin menangis.").analysis().mood());
        assertEquals(Mood.ANXIOUS, lexicon.analyzeEntry("Ujian", "Aku cemas dan khawatir, jantung deg-degan terus.").analysis().mood());
        assertEquals(Mood.ANGRY, lexicon.analyzeEntry("Macet", "Aku kesal dan marah sekali pada mereka.").analysis().mood());
        assertEquals(Mood.CALM, lexicon.analyzeEntry("Pagi", "Pagi yang tenang dan damai, aku santai.").analysis().mood());
    }

    @Test
    void lexiconInfersMoodFromSituationWithoutEmotionWords() {
        EntryInsight busy = lexicon.analyzeEntry("minggu sibuk",
                "dalam minggu ini, kami mempunyai banyak tugas, praktikum, bahkan sampai proyek yang harus kami kerjakan dengan serius.");
        assertEquals(Mood.ANXIOUS, busy.analysis().mood());
        assertTrue(busy.analysis().score() <= 2);
        assertTrue(busy.analysis().triggers().contains("Beban tugas"));
        assertTrue(busy.analysis().description().contains("banyak tugas"));

        EntryInsight trip = lexicon.analyzeEntry("liburan", "hari ini aku menikmati liburku dengan gembira. aku banyak menghabiskan waktuku dengan keluargaku.");
        assertEquals(Mood.HAPPY, trip.analysis().mood());
        assertEquals(5, trip.analysis().score());
        assertTrue(trip.analysis().triggers().contains("Waktu santai"));
        assertTrue(trip.analysis().triggers().contains("Keluarga"));
        assertFalse(trip.reflection().affirmation().isBlank());

        EntryInsight tired = lexicon.analyzeEntry("Capek", "Kurang tidur karena begadang, badan lelah sekali dan jenuh.");
        assertTrue(tired.analysis().triggers().contains("Kelelahan"));
        assertTrue(tired.analysis().score() <= 3);
    }

    @Test
    void lexiconAnalysisQuotesTheWriterAndIsLongerThanOneLine() {
        EntryInsight in = lexicon.analyzeEntry("Tugas", "Tugasku seakan tidak selesai-selesai. Waktu kosong lenyap bahkan untuk beristirahat.");
        String d = in.analysis().description();
        assertTrue(d.contains("\u201C"));
        assertTrue(d.contains("dari 5"));
        assertTrue(d.length() > 150);
        assertTrue(in.reflection().insight().length() > 150);
        assertEquals(3, in.reflection().questions().size());
        assertFalse(d.contains("analisis lokal berbasis kata kunci"));
    }

    @Test
    void lexiconFallsBackToNeutralWithStillSpecificText() {
        EntryInsight n = lexicon.analyzeEntry("Rutinitas", "Hari ini aku pergi ke kantor lalu pulang.");
        assertEquals(Mood.NEUTRAL, n.analysis().mood());
        assertEquals(3, n.analysis().score());
        assertTrue(n.analysis().triggers().isEmpty());
        assertTrue(n.analysis().description().contains("pergi ke kantor"));
        assertEquals(Mood.HAPPY, lexicon.analyzeEntry("Day", "I feel happy and grateful today").analysis().mood());
    }

    @Test
    void lexiconHonorsNegationAndReportsKeywords() {
        MoodAnalysis a = lexicon.analyzeEntry("Kecewa", "Aku tidak senang hari ini, sedih sekali dan kecewa.").analysis();
        assertEquals(Mood.SAD, a.mood());
        assertFalse(a.keywords().contains("senang"));
        assertTrue(a.keywords().contains("sedih"));
        assertTrue(a.confidence() >= 52 && a.confidence() <= 92);
    }

    @Test
    void lexiconBreaksTiesTowardHeavierEmotion() {
        assertEquals(Mood.SAD, lexicon.analyzeEntry("Campur", "senang sedih").analysis().mood());
    }

    @Test
    void lexiconCrisisPhrasesGetScoreOneAndSafetyNote() {
        EntryInsight c = lexicon.analyzeEntry("Berat", "Aku sudah tidak kuat dan ingin mati rasanya.");
        assertEquals(1, c.analysis().score());
        assertEquals(Mood.SAD, c.analysis().mood());
        assertTrue(c.analysis().description().contains("berharga"));
        assertTrue(c.reflection().insight().contains("layanan darurat"));
        assertTrue(c.reflection().smallStep().contains("Hubungi"));
    }

    @Test
    void lexiconReflectionIsSupportiveForEveryMood() {
        Reflection normal = lexicon.reflect("Judul", "Aku cemas besok presentasi.", Mood.ANXIOUS);
        assertFalse(normal.insight().isEmpty());
        assertTrue(normal.questions().size() >= 2);
        assertFalse(normal.insight().contains("layanan darurat"));
        for (Mood m : Mood.values()) {
            Reflection r = lexicon.reflect("J", "isi", m);
            assertFalse(r.insight().isBlank());
            assertFalse(r.smallStep().isBlank());
            assertFalse(r.affirmation().isBlank());
            assertFalse(r.insight().toLowerCase().contains("diagnosis"));
        }
        assertTrue(lexicon.reflect("x", "I think about suicide", Mood.SAD).insight().contains("layanan darurat"));
    }

    @Test
    void lexiconCoversEveryThemeAndMood() {
        String[] texts = {
                "Ujian besok dan aku belum belajar, dosen galak.", "Gaji belum cair, tagihan menumpuk dan uang menipis.",
                "Bertengkar dengan teman, salah paham terus.", "Aku sendirian di kos, sepi, ditinggal semua.",
                "Pacarku mengabaikanku dan aku bingung soal masa depan karier.",
                "Aku sakit demam seharian, minum obat dan istirahat.", "Sore hari rebahan sambil minum kopi, hujan turun, tenang.",
                "Akhirnya lulus dan menang lomba, juara satu!", "Nongkrong sama sahabat, seru dan tertawa."};
        for (String t : texts) {
            EntryInsight in = lexicon.analyzeEntry("Catatan", t);
            assertFalse(in.analysis().description().isBlank(), t);
            assertFalse(in.reflection().insight().isBlank(), t);
            assertTrue(in.analysis().score() >= 1 && in.analysis().score() <= 5, t);
            assertFalse(in.analysis().triggers().isEmpty(), t);
        }
    }

    @Test
    void lexiconComfortNoteMatchesFeelingAndSituation() {
        for (Mood m : Mood.values()) {
            ComfortNote n = lexicon.comfort(m, "banyak tugas menumpuk", List.of("jurnal kemarin"));
            assertFalse(n.message().isBlank());
            assertEquals(3, n.actions().size());
        }
        ComfortNote plain = lexicon.comfort(Mood.SAD, null, null);
        assertFalse(plain.message().contains("Soal"));
        assertTrue(lexicon.comfort(Mood.SAD, "x".repeat(200), List.of()).message().contains("\u2026"));
        assertTrue(lexicon.comfort(Mood.SAD, "hmm", List.of()).message().contains("wajar bila itu terasa"));
    }

    @Test
    void lexiconWeeklyDigestSummarizesScoresTriggersAndTrend() {
        List<WeeklyEntryInput> week = List.of(
                new WeeklyEntryInput(LocalDate.of(2026, 12, 7), Mood.SAD, 2, List.of("lelah"), List.of("Kelelahan"), "a"),
                new WeeklyEntryInput(LocalDate.of(2026, 12, 8), Mood.HAPPY, 4, List.of(), List.of(), "b"),
                new WeeklyEntryInput(LocalDate.of(2026, 12, 9), Mood.HAPPY, 5, List.of("kopi"), List.of("Kelelahan"), "c"),
                new WeeklyEntryInput(LocalDate.of(2026, 12, 10), Mood.HAPPY, 5, List.of("teh"), List.of(), "d"));
        WeeklyDigest d = lexicon.summarizeWeek(week);
        assertTrue(d.summary().contains("4 jurnal"));
        assertTrue(d.summary().contains("rata-rata skor"));
        assertTrue(d.summary().contains("bahagia"));
        assertTrue(d.summary().contains("membaik"));
        assertTrue(d.summary().contains("Kelelahan"));
        assertTrue(d.highlights().size() >= 2 && d.highlights().size() <= 3);
        assertFalse(d.advice().isBlank());

        List<WeeklyEntryInput> falling = List.of(
                new WeeklyEntryInput(LocalDate.of(2026, 12, 7), Mood.HAPPY, 3, List.of(), List.of(), "a"),
                new WeeklyEntryInput(LocalDate.of(2026, 12, 8), Mood.HAPPY, 3, List.of(), List.of(), "b"),
                new WeeklyEntryInput(LocalDate.of(2026, 12, 9), Mood.SAD, 1, List.of(), List.of("Konflik"), "c"),
                new WeeklyEntryInput(LocalDate.of(2026, 12, 10), Mood.SAD, 1, List.of(), List.of("Konflik"), "d"));
        assertTrue(lexicon.summarizeWeek(falling).summary().contains("menurun"));
        List<WeeklyEntryInput> flat = List.of(
                new WeeklyEntryInput(LocalDate.of(2026, 12, 7), Mood.CALM, 3, List.of(), List.of(), "a"),
                new WeeklyEntryInput(LocalDate.of(2026, 12, 8), Mood.CALM, 3, List.of(), List.of(), "b"),
                new WeeklyEntryInput(LocalDate.of(2026, 12, 9), Mood.CALM, 3, List.of(), List.of(), "c"),
                new WeeklyEntryInput(LocalDate.of(2026, 12, 10), Mood.CALM, 3, List.of(), List.of(), "d"));
        WeeklyDigest steady = lexicon.summarizeWeek(flat);
        assertTrue(steady.summary().contains("stabil"));
        assertTrue(lexicon.summarizeWeek(falling).advice().contains("konflik"));

        WeeklyDigest single = lexicon.summarizeWeek(List.of(week.get(0)));
        assertTrue(single.summary().contains("1 jurnal"));
        assertEquals("Analisis lokal", lexicon.providerName());
        assertFalse(lexicon.isExternal());
    }
}

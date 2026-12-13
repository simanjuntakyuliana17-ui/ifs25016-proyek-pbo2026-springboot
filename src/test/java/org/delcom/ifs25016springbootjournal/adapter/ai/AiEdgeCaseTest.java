package org.delcom.ifs25016springbootjournal.adapter.ai;

import com.sun.net.httpserver.HttpServer;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.exception.AiServiceException;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.WeeklyEntryInput;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Kasus tepi layanan AI: server tiruan lokal (tanpa memanggil API nyata) dan teks jurnal yang tidak lazim. */
class AiEdgeCaseTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 7);

    private static String chat(String content) {
        return "{\"choices\":[{\"message\":{\"content\":" + MiniJson.quote(content) + "}}]}";
    }

    @Test
    void clientSendsRequestsAndTranslatesHttpErrors() throws IOException {
        AtomicInteger status = new AtomicInteger(200);
        AtomicReference<String> body = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            exchange.getRequestBody().readAllBytes();
            byte[] out = body.get().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status.get(), out.length);
            exchange.getResponseBody().write(out);
            exchange.close();
        });
        server.start();
        String endpoint = "http://127.0.0.1:" + server.getAddress().getPort();
        try {
            OpenAiJournalAiService ai = new OpenAiJournalAiService(endpoint, "kunci", " ", Duration.ofSeconds(5));
            body.set(chat("{\"mood\":\"HAPPY\",\"score\":5,\"description\":\"ceria\",\"insight\":\"baik\"}"));
            assertEquals(Mood.HAPPY, ai.analyzeEntry("Judul", "Isi").analysis().mood());
            body.set(chat("{\"insight\":\"bagus\"}"));
            assertNotNull(ai.reflect("Judul", "Isi", Mood.CALM));
            body.set(chat("{\"message\":\"tenang\"}"));
            assertEquals("tenang", ai.comfort(Mood.SAD, null, null).message());
            body.set(chat("{\"summary\":\"ringkas\"}"));
            assertEquals("ringkas", ai.summarizeWeek(List.of(
                    new WeeklyEntryInput(DAY, Mood.CALM, 4, List.of(), List.of(), ""))).summary());
            body.set(chat("halo"));
            assertEquals("halo", ai.complete("sistem", "pengguna"));
            assertNotNull(new OpenAiJournalAiService(endpoint, "kunci", null, Duration.ofSeconds(5)).providerName());

            for (int code : new int[]{401, 403, 429, 500}) {
                status.set(code);
                assertThrows(AiServiceException.class, () -> ai.complete("s", "u"));
            }
            Thread.currentThread().interrupt();
            assertThrows(AiServiceException.class, () -> ai.complete("s", "u"));
            assertTrue(Thread.interrupted());
        } finally {
            server.stop(0);
        }
        OpenAiJournalAiService offline = new OpenAiJournalAiService(endpoint, "kunci", "model", Duration.ofSeconds(2));
        assertThrows(AiServiceException.class, () -> offline.complete("s", "u"));
    }

    @Test
    void unexpectedResponseShapesAreRejected() {
        for (String body : new String[]{"[]", "{}", "{\"choices\":1}", "{\"choices\":[]}", "{\"choices\":[1]}",
                "{\"choices\":[{\"message\":1}]}", "{\"choices\":[{\"message\":{\"content\":1}}]}", "bukan json"}) {
            assertThrows(AiServiceException.class, () -> OpenAiJournalAiService.extractContent(body), body);
        }
    }

    @Test
    void parserIgnoresUnusableValues() {
        String longWord = "k".repeat(500);
        var insight = AiResponseParser.parseEntry("{\"mood\":\"SAD\",\"confidence\":0,\"score\":2,\"insight\":\"a\","
                + "\"description\":\"alasan\",\"analysis\":\"   \",\"keywords\":[1,\" \",\"" + longWord + "\",\"b\",\"c\",\"d\",\"e\",\"f\","
                + "\"g\",\"h\",\"i\",\"j\"]}");
        assertEquals(0, insight.analysis().confidence());
        assertTrue(insight.analysis().keywords().stream().allMatch(k -> k.length() < 500));
    }

    @Test
    void jsonHelpersHandleBrokenInput() {
        assertEquals("} {", MiniJson.extractJson("} {"));
        assertEquals("{ belum selesai", MiniJson.extractJson("{ belum selesai"));
        assertEquals("a\rb", MiniJson.parse(MiniJson.quote("a\rb")));
        for (String bad : new String[]{"{\"a\":1 \"b\":2}", "\"abc\\", "{\"a\":1", "[1", "1e", "@"}) {
            assertThrows(IllegalArgumentException.class, () -> MiniJson.parse(bad), bad);
        }
        assertEquals(100.0, MiniJson.parse("1E2"));
    }

    @Test
    void promptsHandleOptionalData() {
        assertTrue(AiPrompts.comfortUser(Mood.SAD, null, null).contains("tidak diceritakan"));
        assertTrue(AiPrompts.comfortUser(Mood.SAD, " ", List.of()).contains("tidak diceritakan"));
        assertTrue(AiPrompts.comfortUser(Mood.SAD, "capek", List.of("kemarin")).contains("kemarin"));
        String weekly = AiPrompts.weeklyUser(List.of(
                new WeeklyEntryInput(DAY, Mood.CALM, 4, List.of(), List.of(), ""),
                new WeeklyEntryInput(DAY, Mood.SAD, 2, List.of("kata"), List.of("Tidur"), "")));
        assertTrue(weekly.contains("Tidur"));
    }

    @Test
    void localAnalysisHandlesUnusualText() {
        LexiconJournalAiService ai = new LexiconJournalAiService();
        assertNotNull(ai.analyzeEntry("", "ok").analysis().mood());
        assertNotNull(ai.analyzeEntry("...", "- - ...").analysis().mood());
        assertNotNull(ai.analyzeEntry("Hari", "Tidak senang, tidak seru, tidak susah. Banyak").analysis().mood());
        assertNotNull(ai.analyzeEntry("Hari", "banyak orang. banyak sekali. banyak tugas.").analysis().mood());
        assertNotNull(ai.analyzeEntry("Hari", "banyak cerita hari ini").analysis().mood());
        assertNotNull(ai.analyzeEntry("Ya", "seru seru senang senang").analysis().mood());
        assertEquals(4, ai.analyzeEntry("Ya", "Hari ini senang").analysis().score());

        assertEquals(3, ai.analyzeEntry("Hari", "jelek ribet sumpek").analysis().score());

        var heavy = ai.analyzeEntry("Berat",
                "Aku cemas banget, takut banget, panik sekali, gelisah parah, stres banget.").analysis();
        assertEquals(1, heavy.score());

        var busy = ai.analyzeEntry("Campur", "Tugas deadline menumpuk, ujian besok, kurang tidur, keluarga, teman, "
                + "uang habis, sakit kepala, pacar marah, liburan ke pantai, olahraga pagi, kampus, dosen.").analysis();
        assertEquals(4, busy.triggers().size());
        assertTrue(busy.keywords().size() <= 5);

        assertNotNull(ai.analyzeEntry("Panjang", "tugas" + "nyaaaaaaaaaaaaaaaaaaaaaaaaaaaa").analysis());
        assertNotNull(ai.analyzeEntry("Panjang", "a".repeat(150) + " sedih").analysis());
        assertNotNull(ai.analyzeEntry("Panjang", "a " + "b".repeat(150)).analysis());

        for (Mood mood : Mood.values()) {
            assertFalse(ai.reflect("", "ok", mood).insight().isBlank());
            assertFalse(ai.comfort(mood, null, null).actions().isEmpty());
            assertFalse(ai.comfort(mood, " ", List.of()).message().isBlank());
        }
        assertTrue(ai.comfort(Mood.SAD, "x".repeat(120), List.of("a")).message().contains("…"));
        assertNotNull(ai.comfort(Mood.SAD, "tugas menumpuk", List.of()).message());
    }

    @Test
    void localWeeklySummaryCoversTrendsAndTies() {
        LexiconJournalAiService ai = new LexiconJournalAiService();
        WeeklyEntryInput low = new WeeklyEntryInput(DAY, Mood.SAD, 1, List.of(), List.of(), "");
        WeeklyEntryInput high = new WeeklyEntryInput(DAY.plusDays(1), Mood.HAPPY, 5, List.of("senang"), List.of("Teman"), "");
        WeeklyEntryInput mid = new WeeklyEntryInput(DAY.plusDays(2), Mood.CALM, 3, List.of(), List.of("Tugas", "Teman"), "");

        assertNotNull(ai.summarizeWeek(List.of(low)).summary());
        assertNotNull(ai.summarizeWeek(List.of(mid, mid)).summary());
        assertTrue(ai.summarizeWeek(List.of(low, low, high, high)).summary().contains("membaik"));
        assertTrue(ai.summarizeWeek(List.of(high, high, low, low)).summary().contains("menurun"));
        assertTrue(ai.summarizeWeek(List.of(mid, mid, mid, mid)).summary().contains("stabil"));
        assertNotNull(ai.summarizeWeek(List.of(high, low)).advice());
        assertNotNull(ai.summarizeWeek(List.of(low, mid)).advice());
        assertNotNull(ai.summarizeWeek(List.of(high, mid)).highlights());
    }
}

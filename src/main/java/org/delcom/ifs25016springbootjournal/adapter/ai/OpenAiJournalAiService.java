package org.delcom.ifs25016springbootjournal.adapter.ai;

import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.exception.AiServiceException;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.ComfortNote;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.EntryInsight;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.Reflection;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.WeeklyDigest;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.WeeklyEntryInput;
import org.delcom.ifs25016springbootjournal.domain.port.IJournalAiService;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Adapter HTTP untuk API kompatibel OpenAI ({@code POST {endpoint}/chat/completions}).
 * Endpoint, kunci, dan model berasal dari .env. Kunci API tidak pernah ikut ke pesan error.
 */
public class OpenAiJournalAiService implements IJournalAiService {

    private static final String DEFAULT_ENDPOINT = "https://api.openai.com/v1";
    private static final String PATH = "/chat/completions";

    private final HttpClient http;
    private final URI uri;
    private final String apiKey;
    private final String model;
    private final Duration timeout;

    public OpenAiJournalAiService(String endpoint, String apiKey, String model, Duration timeout) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalArgumentException("OPENAI_KEY wajib diisi untuk memakai layanan AI.");
        }
        this.uri = buildUri(endpoint);
        this.apiKey = apiKey.trim();
        this.model = (model == null || model.isBlank()) ? "gpt-4o-mini" : model.trim();
        this.timeout = timeout;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    static URI buildUri(String endpoint) {
        String base = (endpoint == null || endpoint.isBlank()) ? DEFAULT_ENDPOINT : endpoint.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        if (!base.endsWith(PATH)) {
            base = base + PATH;
        }
        try {
            return URI.create(base);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("OPENAI_ENDPOINT tidak valid: " + endpoint, e);
        }
    }

    @Override
    public EntryInsight analyzeEntry(String title, String content) {
        return AiResponseParser.parseEntry(
                complete(AiPrompts.ENTRY_SYSTEM, AiPrompts.entryUser(title, content), 0.6, 1100));
    }

    @Override
    public Reflection reflect(String title, String content, Mood mood) {
        return AiResponseParser.parseReflection(
                complete(AiPrompts.REFLECT_SYSTEM, AiPrompts.reflectUser(title, content, mood), 0.8, 800));
    }

    @Override
    public ComfortNote comfort(Mood feeling, String situation, List<String> recent) {
        return AiResponseParser.parseComfort(
                complete(AiPrompts.COMFORT_SYSTEM, AiPrompts.comfortUser(feeling, situation, recent), 0.8, 600));
    }

    @Override
    public WeeklyDigest summarizeWeek(List<WeeklyEntryInput> entries) {
        return AiResponseParser.parseDigest(complete(AiPrompts.WEEKLY_SYSTEM, AiPrompts.weeklyUser(entries), 0.6, 900));
    }

    @Override
    public String providerName() {
        return model;
    }

    @Override
    public boolean isExternal() {
        return true;
    }

    /** Mengirim satu permintaan chat dan mengembalikan teks jawaban model. */
    String complete(String system, String user) {
        return complete(system, user, 0.6, 900);
    }

    /** Variasi dengan suhu (kreativitas) dan batas token jawaban yang dapat diatur per jenis permintaan. */
    String complete(String system, String user, double temperature, int maxTokens) {
        String body = "{\"model\":" + MiniJson.quote(model)
                + ",\"temperature\":" + temperature + ",\"max_tokens\":" + maxTokens + ",\"messages\":["
                + "{\"role\":\"system\",\"content\":" + MiniJson.quote(system) + "},"
                + "{\"role\":\"user\",\"content\":" + MiniJson.quote(user) + "}]}";
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response;
        try {
            response = http.send(request, BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new AiServiceException("Tidak dapat terhubung ke layanan AI. Periksa koneksi dan OPENAI_ENDPOINT.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiServiceException("Permintaan ke layanan AI dibatalkan.", e);
        }

        int status = response.statusCode();
        if (status == 401 || status == 403) {
            throw new AiServiceException("Kunci API ditolak (HTTP " + status + "). Periksa OPENAI_KEY.");
        }
        if (status == 429) {
            throw new AiServiceException("Batas permintaan AI tercapai. Coba lagi sebentar lagi.");
        }
        if (status / 100 != 2) {
            throw new AiServiceException("Layanan AI mengembalikan HTTP " + status + ".");
        }
        return extractContent(response.body());
    }

    /** Membaca {@code choices[0].message.content} dari respons chat completions. */
    static String extractContent(String body) {
        try {
            if (MiniJson.parse(body) instanceof Map<?, ?> root
                    && root.get("choices") instanceof List<?> choices && !choices.isEmpty()
                    && choices.get(0) instanceof Map<?, ?> first
                    && first.get("message") instanceof Map<?, ?> message
                    && message.get("content") instanceof String content) {
                return content;
            }
        } catch (IllegalArgumentException e) {
            throw new AiServiceException("Respons layanan AI tidak bisa dibaca.", e);
        }
        throw new AiServiceException("Format respons layanan AI tidak dikenali.");
    }
}

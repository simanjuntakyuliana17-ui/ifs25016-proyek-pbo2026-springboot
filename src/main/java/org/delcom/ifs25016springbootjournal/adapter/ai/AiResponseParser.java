package org.delcom.ifs25016springbootjournal.adapter.ai;

import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.exception.AiServiceException;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.ComfortNote;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.EntryInsight;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.MoodAnalysis;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.Reflection;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.WeeklyDigest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Mengubah jawaban teks AI (JSON-only) menjadi value object domain, dengan validasi ketat. */
final class AiResponseParser {

    private AiResponseParser() {
    }

    static EntryInsight parseEntry(String raw) {
        Map<String, Object> root = root(raw);
        Mood mood = Mood.parse(text(root, 30, "mood"))
                .orElseThrow(() -> new AiServiceException("AI tidak mengembalikan mood yang dikenali."));
        String analysis = text(root, 1200, "analysis", "reason", "description");
        if (analysis.isEmpty()) {
            throw new AiServiceException("AI tidak mengembalikan penjelasan suasana hati.");
        }
        int score = score(root.get("score"), mood);
        MoodAnalysis moodAnalysis = new MoodAnalysis(mood, score, confidence(root.get("confidence")),
                list(root, 5, 40, "keywords"), analysis, list(root, 4, 40, "triggers"));
        return new EntryInsight(moodAnalysis, reflectionFrom(root));
    }

    static Reflection parseReflection(String raw) {
        return reflectionFrom(root(raw));
    }

    private static Reflection reflectionFrom(Map<String, Object> root) {
        String insight = text(root, 1200, "reflection", "insight");
        if (insight.isEmpty()) {
            throw new AiServiceException("AI tidak mengembalikan refleksi.");
        }
        return new Reflection(insight, list(root, 3, 240, "questions"),
                text(root, 400, "smallStep", "step", "action"), text(root, 240, "affirmation"));
    }

    static ComfortNote parseComfort(String raw) {
        Map<String, Object> root = root(raw);
        String message = text(root, 1200, "message", "comfort");
        if (message.isEmpty()) {
            throw new AiServiceException("AI tidak mengembalikan pesan penghiburan.");
        }
        return new ComfortNote(message, list(root, 4, 200, "actions"));
    }

    static WeeklyDigest parseDigest(String raw) {
        Map<String, Object> root = root(raw);
        String summary = text(root, 1600, "summary");
        if (summary.isEmpty()) {
            throw new AiServiceException("AI tidak mengembalikan ringkasan.");
        }
        return new WeeklyDigest(summary, list(root, 3, 300, "highlights"), text(root, 600, "advice"));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> root(String raw) {
        try {
            Object parsed = MiniJson.parse(MiniJson.extractJson(raw));
            if (parsed instanceof Map<?, ?> map) {
                return (Map<String, Object>) map;
            }
        } catch (IllegalArgumentException e) {
            throw new AiServiceException("Jawaban AI bukan JSON yang valid.", e);
        }
        throw new AiServiceException("Jawaban AI bukan objek JSON.");
    }

    /** Teks dari kunci pertama yang terisi, dipangkas ke {@code max}; kosong bila tidak ada. */
    private static String text(Map<String, Object> map, int max, String... keys) {
        for (String key : keys) {
            Object v = map.get(key);
            if (v instanceof String s && !s.isBlank()) {
                String t = s.trim();
                return t.length() > max ? t.substring(0, max) : t;
            }
        }
        return "";
    }

    private static List<String> list(Map<String, Object> map, int maxItems, int maxLen, String key) {
        List<String> out = new ArrayList<>();
        if (map.get(key) instanceof List<?> items) {
            for (Object item : items) {
                if (item instanceof String s && !s.isBlank() && out.size() < maxItems) {
                    String t = s.trim();
                    out.add(t.length() > maxLen ? t.substring(0, maxLen) : t);
                }
            }
        }
        return out;
    }

    /** Skor 1-5; bila hilang/tidak valid dipakai skor bawaan mood. */
    private static int score(Object value, Mood mood) {
        if (value instanceof Number n) {
            return (int) Math.max(1, Math.min(5, Math.round(n.doubleValue())));
        }
        if (value instanceof String s) {
            try {
                return (int) Math.max(1, Math.min(5, Math.round(Double.parseDouble(s.trim()))));
            } catch (NumberFormatException ignored) {
                // jatuh ke skor bawaan
            }
        }
        return mood.defaultScore();
    }

    private static int confidence(Object value) {
        if (value instanceof Number n) {
            double d = n.doubleValue();
            if (d > 0 && d <= 1) {
                d *= 100; // sebagian model memberi 0.85, bukan 85
            }
            return (int) Math.max(0, Math.min(100, Math.round(d)));
        }
        return 70;
    }
}

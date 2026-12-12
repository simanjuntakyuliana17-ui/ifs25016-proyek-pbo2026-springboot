package org.delcom.ifs25016springbootjournal;

import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.exception.AiServiceException;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.ComfortNote;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.EntryInsight;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.MoodAnalysis;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.Reflection;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.WeeklyDigest;
import org.delcom.ifs25016springbootjournal.domain.model.AiResults.WeeklyEntryInput;
import org.delcom.ifs25016springbootjournal.domain.port.IFileStorage;
import org.delcom.ifs25016springbootjournal.domain.port.IJournalAiService;
import org.delcom.ifs25016springbootjournal.domain.port.IPasswordHasher;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/** Objek bantu untuk test: jam tetap, hasher palsu, AI palsu, dan storage palsu. */
public final class TestSupport {

    /** Selasa, 8 Desember 2026. Senin minggu itu adalah 7 Desember. */
    public static final LocalDate TODAY = LocalDate.of(2026, 12, 8);
    public static final LocalDate MONDAY = LocalDate.of(2026, 12, 7);

    private TestSupport() {
    }

    public static Clock clock() {
        return Clock.fixed(Instant.parse("2026-12-08T03:00:00Z"), ZoneOffset.UTC);
    }

    public static final class FakeHasher implements IPasswordHasher {
        @Override
        public String hash(String rawPassword) {
            return "hash:" + rawPassword;
        }

        @Override
        public boolean matches(String rawPassword, String hash) {
            return hash.equals("hash:" + rawPassword);
        }
    }

    /** AI palsu: mood ditentukan {@link #nextMood}, dan setiap panggilan dihitung. */
    public static final class FakeAi implements IJournalAiService {
        public int moodCalls;
        public int reflectCalls;
        public int weeklyCalls;
        public Mood nextMood = Mood.HAPPY;
        public boolean failing;

        @Override
        public EntryInsight analyzeEntry(String title, String content) {
            moodCalls++;
            check();
            return new EntryInsight(
                    new MoodAnalysis(nextMood, 4, 88, List.of("kata", "kunci"), "alasan", List.of("Pemicu AI")),
                    new Reflection("refleksi " + nextMood, List.of("pertanyaan 1", "pertanyaan 2"), "langkah kecil",
                            "penguat"));
        }

        @Override
        public Reflection reflect(String title, String content, Mood mood) {
            reflectCalls++;
            check();
            return new Reflection("refleksi " + mood, List.of("pertanyaan 1", "pertanyaan 2"), "langkah kecil",
                    "penguat");
        }

        @Override
        public ComfortNote comfort(Mood feeling, String situation, List<String> recent) {
            check();
            return new ComfortNote("pesan " + feeling + " " + recent.size(), List.of("aksi"));
        }

        @Override
        public WeeklyDigest summarizeWeek(List<WeeklyEntryInput> entries) {
            weeklyCalls++;
            check();
            return new WeeklyDigest("ringkasan " + entries.size(), List.of("sorotan"), "saran");
        }

        private void check() {
            if (failing) {
                throw new AiServiceException("AI sedang tidak tersedia.");
            }
        }

        @Override
        public String providerName() {
            return "fake";
        }

        @Override
        public boolean isExternal() {
            return false;
        }
    }

    public static final class FakeStorage implements IFileStorage {
        public final List<String> stored = new ArrayList<>();
        public final List<String> deleted = new ArrayList<>();

        @Override
        public String storeImage(byte[] data, String originalName, String subDir) {
            String path = "/uploads/" + subDir + "/" + (stored.size() + 1) + ".png";
            stored.add(path);
            return path;
        }

        @Override
        public void delete(String publicPath) {
            deleted.add(publicPath);
        }
    }
}

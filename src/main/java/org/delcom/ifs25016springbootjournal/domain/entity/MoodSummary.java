package org.delcom.ifs25016springbootjournal.domain.entity;

import org.delcom.ifs25016springbootjournal.domain.model.TextLists;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Ringkasan emosional satu minggu (Senin–Minggu) milik satu pengguna, disimpan sebagai cache. */
public class MoodSummary {
    private Integer id;
    private Integer userId;
    private LocalDate weekStart;
    private LocalDate weekEnd;
    private Mood dominantMood;
    private int entryCount;
    private String moodCounts;
    private String summary;
    private String highlights;
    private String advice;
    private String sourceHash;
    private LocalDateTime createdAt;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Integer getUserId() { return userId; }
    public void setUserId(Integer userId) { this.userId = userId; }
    public LocalDate getWeekStart() { return weekStart; }
    public void setWeekStart(LocalDate weekStart) { this.weekStart = weekStart; }
    public LocalDate getWeekEnd() { return weekEnd; }
    public void setWeekEnd(LocalDate weekEnd) { this.weekEnd = weekEnd; }
    public Mood getDominantMood() { return dominantMood; }
    public void setDominantMood(Mood dominantMood) { this.dominantMood = dominantMood; }
    public int getEntryCount() { return entryCount; }
    public void setEntryCount(int entryCount) { this.entryCount = entryCount; }
    public String getMoodCounts() { return moodCounts; }
    public void setMoodCounts(String moodCounts) { this.moodCounts = moodCounts; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public String getHighlights() { return highlights; }
    public void setHighlights(String highlights) { this.highlights = highlights; }
    public String getAdvice() { return advice; }
    public void setAdvice(String advice) { this.advice = advice; }
    public String getSourceHash() { return sourceHash; }
    public void setSourceHash(String sourceHash) { this.sourceHash = sourceHash; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public List<String> highlightList() {
        return TextLists.split(highlights);
    }

    /** Jumlah jurnal per mood, di-decode dari format "HAPPY:2,SAD:1". */
    public Map<Mood, Long> countsMap() {
        return decodeCounts(moodCounts);
    }

    public static String encodeCounts(Map<Mood, Long> counts) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Mood, Long> e : counts.entrySet()) {
            if (e.getValue() != null && e.getValue() > 0) {
                if (sb.length() > 0) {
                    sb.append(',');
                }
                sb.append(e.getKey().name()).append(':').append(e.getValue());
            }
        }
        return sb.toString();
    }

    public static Map<Mood, Long> decodeCounts(String raw) {
        Map<Mood, Long> out = new EnumMap<>(Mood.class);
        if (raw == null || raw.isBlank()) {
            return out;
        }
        for (String part : raw.split(",")) {
            String[] kv = part.split(":");
            if (kv.length != 2) {
                continue;
            }
            Mood.parse(kv[0]).ifPresent(m -> {
                try {
                    out.put(m, Long.parseLong(kv[1].trim()));
                } catch (NumberFormatException ignored) {
                    // entri rusak diabaikan
                }
            });
        }
        return out;
    }
}

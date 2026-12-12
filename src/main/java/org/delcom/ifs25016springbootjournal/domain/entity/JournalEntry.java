package org.delcom.ifs25016springbootjournal.domain.entity;

import org.delcom.ifs25016springbootjournal.domain.model.TextLists;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Catatan jurnal milik satu pengguna. Hasil analisis AI (mood, refleksi) disimpan di entity yang
 * sama beserta {@code contentHash}, sehingga halaman tidak perlu menganalisis ulang.
 */
public class JournalEntry {
    private Integer id;
    private Integer userId;
    private String title;
    private String content;
    private LocalDate entryDate;

    private Mood mood;
    private Integer moodConfidence;
    private String moodKeywords;
    private String moodReason;

    private String reflection;
    private String reflectionQuestions;
    private String reflectionStep;
    private String reflectionAffirmation;

    /** Skor suasana hati 1 (sangat berat) sampai 5 (sangat baik), dari AI. */
    private Integer moodScore;
    private JournalCategory category;
    /** Tag bebas dari pengguna, satu per baris. */
    private String tags;
    /** Faktor pemicu pilihan pengguna, satu per baris. */
    private String triggers;
    /** Faktor pemicu yang terbaca AI dari teks, satu per baris. */
    private String aiTriggers;

    private String contentHash;
    private LocalDateTime analyzedAt;
    private LocalDateTime reflectedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Integer getUserId() { return userId; }
    public void setUserId(Integer userId) { this.userId = userId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public LocalDate getEntryDate() { return entryDate; }
    public void setEntryDate(LocalDate entryDate) { this.entryDate = entryDate; }
    public Mood getMood() { return mood; }
    public void setMood(Mood mood) { this.mood = mood; }
    public Integer getMoodConfidence() { return moodConfidence; }
    public void setMoodConfidence(Integer moodConfidence) { this.moodConfidence = moodConfidence; }
    public String getMoodKeywords() { return moodKeywords; }
    public void setMoodKeywords(String moodKeywords) { this.moodKeywords = moodKeywords; }
    public String getMoodReason() { return moodReason; }
    public void setMoodReason(String moodReason) { this.moodReason = moodReason; }
    public String getReflection() { return reflection; }
    public void setReflection(String reflection) { this.reflection = reflection; }
    public String getReflectionQuestions() { return reflectionQuestions; }
    public void setReflectionQuestions(String reflectionQuestions) { this.reflectionQuestions = reflectionQuestions; }
    public String getReflectionStep() { return reflectionStep; }
    public void setReflectionStep(String reflectionStep) { this.reflectionStep = reflectionStep; }
    public String getReflectionAffirmation() { return reflectionAffirmation; }
    public void setReflectionAffirmation(String reflectionAffirmation) { this.reflectionAffirmation = reflectionAffirmation; }
    public Integer getMoodScore() { return moodScore; }
    public void setMoodScore(Integer moodScore) { this.moodScore = moodScore; }
    public JournalCategory getCategory() { return category; }
    public void setCategory(JournalCategory category) { this.category = category; }
    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }
    public String getTriggers() { return triggers; }
    public void setTriggers(String triggers) { this.triggers = triggers; }
    public String getAiTriggers() { return aiTriggers; }
    public void setAiTriggers(String aiTriggers) { this.aiTriggers = aiTriggers; }
    public String getContentHash() { return contentHash; }
    public void setContentHash(String contentHash) { this.contentHash = contentHash; }
    public LocalDateTime getAnalyzedAt() { return analyzedAt; }
    public void setAnalyzedAt(LocalDateTime analyzedAt) { this.analyzedAt = analyzedAt; }
    public LocalDateTime getReflectedAt() { return reflectedAt; }
    public void setReflectedAt(LocalDateTime reflectedAt) { this.reflectedAt = reflectedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public boolean isAnalyzed() {
        return mood != null;
    }

    public boolean hasReflection() {
        return reflection != null && !reflection.isBlank();
    }

    public List<String> keywordList() {
        return TextLists.split(moodKeywords);
    }

    public List<String> questionList() {
        return TextLists.split(reflectionQuestions);
    }

    public List<String> tagList() {
        return TextLists.split(tags);
    }

    public List<String> triggerList() {
        return TextLists.split(triggers);
    }

    public List<String> aiTriggerList() {
        return TextLists.split(aiTriggers);
    }

    /** Pemicu pilihan pengguna ditambah yang terbaca AI, tanpa duplikat (tidak peduli huruf besar/kecil). */
    public List<String> allTriggers() {
        java.util.Map<String, String> unique = new java.util.LinkedHashMap<>();
        for (String t : triggerList()) {
            unique.putIfAbsent(t.toLowerCase(java.util.Locale.ROOT), t);
        }
        for (String t : aiTriggerList()) {
            unique.putIfAbsent(t.toLowerCase(java.util.Locale.ROOT), t);
        }
        return new java.util.ArrayList<>(unique.values());
    }

    /** Skor 1–5 untuk grafik; jurnal yang belum dianalisis tidak punya skor. */
    public Integer scoreOrNull() {
        if (mood == null) {
            return null;
        }
        return moodScore != null ? moodScore : mood.defaultScore();
    }

    /** Menghapus semua hasil analisis (dipakai saat isi jurnal berubah sehingga analisis lama basi). */
    public void clearAnalysis() {
        mood = null;
        moodConfidence = null;
        moodKeywords = null;
        moodReason = null;
        moodScore = null;
        aiTriggers = null;
        clearReflection();
        contentHash = null;
        analyzedAt = null;
    }

    public void clearReflection() {
        reflection = null;
        reflectionQuestions = null;
        reflectionStep = null;
        reflectionAffirmation = null;
        reflectedAt = null;
    }
}

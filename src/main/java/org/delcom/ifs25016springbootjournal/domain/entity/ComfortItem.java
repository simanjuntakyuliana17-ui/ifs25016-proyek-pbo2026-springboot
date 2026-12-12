package org.delcom.ifs25016springbootjournal.domain.entity;

import java.time.LocalDateTime;

/** Satu isi Kotak P3K Emosional milik pengguna: sesuatu yang menenangkan saat suasana hati sedang berat. */
public class ComfortItem {
    private Integer id;
    private Integer userId;
    private ComfortKind kind;
    private String title;
    private String content;
    /** Mood saat item ini paling berguna; null berarti untuk semua suasana hati. */
    private Mood forMood;
    private LocalDateTime createdAt;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Integer getUserId() { return userId; }
    public void setUserId(Integer userId) { this.userId = userId; }
    public ComfortKind getKind() { return kind; }
    public void setKind(ComfortKind kind) { this.kind = kind; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public Mood getForMood() { return forMood; }
    public void setForMood(Mood forMood) { this.forMood = forMood; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    /** true bila item cocok dipakai saat {@code mood}; item umum selalu cocok. */
    public boolean fits(Mood mood) {
        return forMood == null || mood == null || forMood == mood;
    }
}

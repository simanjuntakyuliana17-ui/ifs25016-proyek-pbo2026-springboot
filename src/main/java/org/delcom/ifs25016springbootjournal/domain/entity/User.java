package org.delcom.ifs25016springbootjournal.domain.entity;

import java.time.LocalDateTime;
import java.time.LocalTime;

/** Akun pengguna. Password hanya disimpan dalam bentuk hash BCrypt. */
public class User {
    private Integer id;
    private String username;
    private String passwordHash;
    private String fullName;
    private Role role;
    private String photoPath;
    private LocalDateTime createdAt;
    private boolean reminderEnabled;
    /** Jam pengingat menulis harian, mis. 20:00. */
    private LocalTime reminderTime = LocalTime.of(20, 0);

    public User() {
    }

    public User(String username, String passwordHash, String fullName, Role role, LocalDateTime createdAt) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.role = role;
        this.createdAt = createdAt;
    }

    public boolean isReminderEnabled() { return reminderEnabled; }
    public void setReminderEnabled(boolean reminderEnabled) { this.reminderEnabled = reminderEnabled; }
    public LocalTime getReminderTime() { return reminderTime; }
    public void setReminderTime(LocalTime reminderTime) { this.reminderTime = reminderTime; }
    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
    public String getPhotoPath() { return photoPath; }
    public void setPhotoPath(String photoPath) { this.photoPath = photoPath; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    /** Nama panggilan untuk sapaan: kata pertama dari nama lengkap. */
    public String firstName() {
        if (fullName == null || fullName.isBlank()) {
            return username;
        }
        return fullName.trim().split("\\s+")[0];
    }
}

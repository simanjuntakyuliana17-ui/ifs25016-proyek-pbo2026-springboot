package org.delcom.ifs25016springbootjournal.usecase;

import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.domain.exception.EntityNotFoundException;
import org.delcom.ifs25016springbootjournal.domain.exception.ValidationException;
import org.delcom.ifs25016springbootjournal.domain.port.IFileStorage;
import org.delcom.ifs25016springbootjournal.domain.port.IPasswordHasher;
import org.delcom.ifs25016springbootjournal.domain.repository.IUserRepository;

import java.time.LocalTime;

/** Ubah nama, password, dan foto profil. */
public class ProfileUseCase {

    private final IUserRepository users;
    private final IPasswordHasher hasher;
    private final IFileStorage storage;

    public ProfileUseCase(IUserRepository users, IPasswordHasher hasher, IFileStorage storage) {
        this.users = users;
        this.hasher = hasher;
        this.storage = storage;
    }

    /** @param newPassword boleh null/kosong bila password tidak diganti */
    public User updateProfile(int userId, String fullName, String newPassword) {
        User user = load(userId);
        String full = fullName == null ? "" : fullName.trim();
        if (full.length() < 2 || full.length() > 100) {
            throw new ValidationException("Nama lengkap wajib diisi (2–100 karakter).");
        }
        user.setFullName(full);
        if (newPassword != null && !newPassword.isEmpty()) {
            AuthUseCase.validatePassword(newPassword);
            user.setPasswordHash(hasher.hash(newPassword));
        }
        return users.save(user);
    }

    /** Mengatur pengingat menulis harian. {@code time} wajib diisi bila pengingat diaktifkan. */
    public User updateReminder(int userId, boolean enabled, LocalTime time) {
        User user = load(userId);
        if (enabled && time == null) {
            throw new ValidationException("Pilih jam pengingat.");
        }
        user.setReminderEnabled(enabled);
        if (time != null) {
            user.setReminderTime(time);
        }
        return users.save(user);
    }

    public User updatePhoto(int userId, byte[] data, String originalName) {
        User user = load(userId);
        String newPath = storage.storeImage(data, originalName, "profile");
        String oldPath = user.getPhotoPath();
        user.setPhotoPath(newPath);
        User saved = users.save(user);
        if (oldPath != null) {
            storage.delete(oldPath);
        }
        return saved;
    }

    public User removePhoto(int userId) {
        User user = load(userId);
        String oldPath = user.getPhotoPath();
        user.setPhotoPath(null);
        User saved = users.save(user);
        if (oldPath != null) {
            storage.delete(oldPath);
        }
        return saved;
    }

    private User load(int userId) {
        return users.findById(userId).orElseThrow(() -> new EntityNotFoundException("Akun tidak ditemukan."));
    }
}

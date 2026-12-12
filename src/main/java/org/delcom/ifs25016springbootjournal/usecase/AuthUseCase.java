package org.delcom.ifs25016springbootjournal.usecase;

import org.delcom.ifs25016springbootjournal.domain.entity.Role;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.domain.exception.EntityNotFoundException;
import org.delcom.ifs25016springbootjournal.domain.exception.ValidationException;
import org.delcom.ifs25016springbootjournal.domain.port.IPasswordHasher;
import org.delcom.ifs25016springbootjournal.domain.repository.IUserRepository;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.regex.Pattern;

/** Registrasi, login, dan seed akun admin. */
public class AuthUseCase {

    private static final Pattern USERNAME = Pattern.compile("^[a-z0-9_.]{3,50}$");
    static final int MIN_PASSWORD = 8;
    static final int MAX_PASSWORD_BYTES = 72; // batas BCrypt

    private final IUserRepository users;
    private final IPasswordHasher hasher;
    private final Clock clock;
    /** Hash palsu agar waktu respons login tidak membocorkan apakah username ada. */
    private final String dummyHash;

    public AuthUseCase(IUserRepository users, IPasswordHasher hasher, Clock clock) {
        this.users = users;
        this.hasher = hasher;
        this.clock = clock;
        this.dummyHash = hasher.hash("timing-dummy-password");
    }

    public User register(String username, String fullName, String password) {
        validatePassword(password);
        return create(username, fullName, password, Role.USER);
    }

    public User login(String username, String password) {
        String name = normalize(username);
        String raw = password == null ? "" : password;
        User user = users.findByUsername(name).orElse(null);
        boolean ok = hasher.matches(raw, user == null ? dummyHash : user.getPasswordHash());
        if (user == null || !ok) {
            throw new ValidationException("Username atau password salah.");
        }
        return user;
    }

    /**
     * Membuat akun admin bila username belum ada; bila sudah ada, dikembalikan apa adanya.
     * Password akun awal berasal dari konfigurasi .env sehingga tidak dikenai batas minimal
     * 8 karakter milik registrasi (hanya wajib terisi dan muat di BCrypt). Pemilik deployment
     * bertanggung jawab memakai password yang kuat di produksi.
     */
    public User ensureAdmin(String username, String fullName, String password) {
        return users.findByUsername(normalize(username)).orElseGet(() -> {
            if (password == null || password.isEmpty()
                    || password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
                throw new ValidationException("ROOT_PASSWORD wajib diisi (maksimal 72 byte).");
            }
            return create(username, fullName, password, Role.ADMIN);
        });
    }

    public User requireUser(int id) {
        return users.findById(id).orElseThrow(() -> new EntityNotFoundException("Akun tidak ditemukan."));
    }

    private User create(String username, String fullName, String password, Role role) {
        String name = normalize(username);
        if (!USERNAME.matcher(name).matches()) {
            throw new ValidationException("Username 3–50 karakter: huruf kecil, angka, titik, atau garis bawah.");
        }
        String full = fullName == null ? "" : fullName.trim();
        if (full.length() < 2 || full.length() > 100) {
            throw new ValidationException("Nama lengkap wajib diisi (2–100 karakter).");
        }
        if (users.findByUsername(name).isPresent()) {
            throw new ValidationException("Username sudah dipakai. Pilih username lain.");
        }
        User user = new User(name, hasher.hash(password), full, role, LocalDateTime.now(clock));
        return users.save(user);
    }

    static void validatePassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD) {
            throw new ValidationException("Password minimal " + MIN_PASSWORD + " karakter.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new ValidationException("Password terlalu panjang (maksimal 72 byte).");
        }
    }

    private static String normalize(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }
}

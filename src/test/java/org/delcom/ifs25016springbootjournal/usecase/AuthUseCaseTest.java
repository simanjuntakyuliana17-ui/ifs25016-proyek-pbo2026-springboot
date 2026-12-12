package org.delcom.ifs25016springbootjournal.usecase;

import org.delcom.ifs25016springbootjournal.TestSupport;
import org.delcom.ifs25016springbootjournal.TestSupport.FakeHasher;
import org.delcom.ifs25016springbootjournal.adapter.repository.inmemory.InMemoryUserRepository;
import org.delcom.ifs25016springbootjournal.domain.entity.Role;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.domain.exception.EntityNotFoundException;
import org.delcom.ifs25016springbootjournal.domain.exception.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthUseCaseTest {

    private AuthUseCase auth;
    private InMemoryUserRepository users;

    @BeforeEach
    void setUp() {
        users = new InMemoryUserRepository();
        auth = new AuthUseCase(users, new FakeHasher(), TestSupport.clock());
    }

    @Test
    void registerCreatesUserRoleWithHashedPasswordAndNormalizedUsername() {
        User u = auth.register("  Rina_01 ", " Rina Putri ", "rahasia123");
        assertNotNull(u.getId());
        assertEquals("rina_01", u.getUsername());
        assertEquals("Rina Putri", u.getFullName());
        assertEquals(Role.USER, u.getRole());
        assertNotEquals("rahasia123", u.getPasswordHash());
        assertEquals(1, users.count());
    }

    @Test
    void registerRejectsInvalidInput() {
        assertThrows(ValidationException.class, () -> auth.register("ab", "Rina", "rahasia123"));
        assertThrows(ValidationException.class, () -> auth.register("rina baru", "Rina", "rahasia123"));
        assertThrows(ValidationException.class, () -> auth.register(null, "Rina", "rahasia123"));
        assertThrows(ValidationException.class, () -> auth.register("rina", "R", "rahasia123"));
        assertThrows(ValidationException.class, () -> auth.register("rina", null, "rahasia123"));
        assertThrows(ValidationException.class, () -> auth.register("rina", "Rina", "pendek"));
        assertThrows(ValidationException.class, () -> auth.register("rina", "Rina", null));
        assertThrows(ValidationException.class, () -> auth.register("rina", "Rina", "x".repeat(73)));
        assertEquals(0, users.count());
    }

    @Test
    void registerRejectsDuplicateUsernameCaseInsensitively() {
        auth.register("rina", "Rina", "rahasia123");
        ValidationException ex = assertThrows(ValidationException.class,
                () -> auth.register("RINA", "Orang Lain", "rahasia123"));
        assertTrue(ex.getMessage().contains("sudah dipakai"));
    }

    @Test
    void loginSucceedsWithCorrectCredentials() {
        User created = auth.register("rina", "Rina", "rahasia123");
        User logged = auth.login(" RINA ", "rahasia123");
        assertEquals(created.getId(), logged.getId());
    }

    @Test
    void loginFailureMessageDoesNotRevealWhichPartWasWrong() {
        auth.register("rina", "Rina", "rahasia123");
        String wrongPassword = assertThrows(ValidationException.class, () -> auth.login("rina", "salah")).getMessage();
        String unknownUser = assertThrows(ValidationException.class, () -> auth.login("tidakada", "rahasia123")).getMessage();
        assertEquals(wrongPassword, unknownUser);
        assertThrows(ValidationException.class, () -> auth.login(null, null));
    }

    @Test
    void ensureAdminCreatesOnceAndKeepsExisting() {
        User first = auth.ensureAdmin("admin", "Administrator", "admin");
        assertEquals(Role.ADMIN, first.getRole());
        User again = auth.ensureAdmin("admin", "Nama Lain", "passwordlain");
        assertEquals(first.getId(), again.getId());
        assertEquals("Administrator", again.getFullName());
        assertEquals(1, users.count());
        // akun admin dari .env bisa langsung login dengan password aslinya
        assertEquals(first.getId(), auth.login("admin", "admin").getId());
    }

    @Test
    void ensureAdminOnlyRequiresANonEmptyPasswordButRegisterKeepsThe8CharPolicy() {
        assertThrows(ValidationException.class, () -> auth.ensureAdmin("root", "Root", ""));
        assertThrows(ValidationException.class, () -> auth.ensureAdmin("root", "Root", null));
        assertThrows(ValidationException.class, () -> auth.ensureAdmin("root", "Root", "x".repeat(73)));
        assertEquals(0, users.count());
        assertThrows(ValidationException.class, () -> auth.register("admin2", "Admin Dua", "admin"));
    }

    @Test
    void requireUserThrowsWhenMissing() {
        User u = auth.register("rina", "Rina", "rahasia123");
        assertSame(u.getId(), auth.requireUser(u.getId()).getId());
        assertThrows(EntityNotFoundException.class, () -> auth.requireUser(999));
    }
}

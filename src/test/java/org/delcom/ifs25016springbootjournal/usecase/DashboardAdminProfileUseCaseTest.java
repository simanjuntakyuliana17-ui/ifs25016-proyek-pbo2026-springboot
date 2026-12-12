package org.delcom.ifs25016springbootjournal.usecase;

import org.delcom.ifs25016springbootjournal.TestSupport;
import org.delcom.ifs25016springbootjournal.TestSupport.FakeAi;
import org.delcom.ifs25016springbootjournal.TestSupport.FakeHasher;
import org.delcom.ifs25016springbootjournal.TestSupport.FakeStorage;
import org.delcom.ifs25016springbootjournal.adapter.repository.inmemory.InMemoryJournalEntryRepository;
import org.delcom.ifs25016springbootjournal.adapter.repository.inmemory.InMemoryMoodSummaryRepository;
import org.delcom.ifs25016springbootjournal.adapter.repository.inmemory.InMemoryUserRepository;
import org.delcom.ifs25016springbootjournal.domain.entity.JournalEntry;
import org.delcom.ifs25016springbootjournal.domain.entity.Mood;
import org.delcom.ifs25016springbootjournal.domain.entity.Role;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.domain.exception.EntityNotFoundException;
import org.delcom.ifs25016springbootjournal.domain.exception.ForbiddenException;
import org.delcom.ifs25016springbootjournal.domain.exception.ValidationException;
import org.delcom.ifs25016springbootjournal.domain.model.ViewModels.DashboardData;
import org.delcom.ifs25016springbootjournal.domain.model.ViewModels.UserOverview;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DashboardAdminProfileUseCaseTest {

    private static final String TEXT = "Catatan harian yang cukup panjang untuk lolos validasi.";

    private InMemoryUserRepository users;
    private InMemoryJournalEntryRepository entries;
    private InMemoryMoodSummaryRepository summaries;
    private FakeAi ai;
    private FakeStorage storage;
    private FakeHasher hasher;
    private JournalUseCase journals;
    private WeeklySummaryUseCase weekly;
    private DashboardUseCase dashboard;
    private AdminUseCase admin;
    private ProfileUseCase profile;
    private AuthUseCase auth;

    private User alice;
    private User bob;
    private User root;

    @BeforeEach
    void setUp() {
        users = new InMemoryUserRepository();
        entries = new InMemoryJournalEntryRepository();
        summaries = new InMemoryMoodSummaryRepository();
        ai = new FakeAi();
        storage = new FakeStorage();
        hasher = new FakeHasher();
        journals = new JournalUseCase(entries, ai, TestSupport.clock());
        weekly = new WeeklySummaryUseCase(entries, summaries, journals, ai, TestSupport.clock());
        dashboard = new DashboardUseCase(entries, summaries, TestSupport.clock());
        admin = new AdminUseCase(users, entries, summaries, storage);
        profile = new ProfileUseCase(users, hasher, storage);
        auth = new AuthUseCase(users, hasher, TestSupport.clock());
        alice = auth.register("alice", "Alice Wonder", "password123");
        bob = auth.register("bob", "Bob Builder", "password123");
        root = auth.ensureAdmin("root", "Root Admin", "password123");
    }

    private void write(User u, LocalDate day, Mood mood) {
        ai.nextMood = mood;
        int id = journals.create(u.getId(), "Judul", TEXT, day).getId();
        journals.analyze(u.getId(), id, false);
    }

    // ---------------- dashboard ----------------

    @Test
    void emptyDashboardHasZeroesAndNoMood() {
        DashboardData d = dashboard.load(alice.getId());
        assertEquals(0, d.totalEntries());
        assertEquals(0, d.entriesThisWeek());
        assertEquals(0, d.streakDays());
        assertNull(d.currentMood());
        assertNull(d.dominantMood());
        assertTrue(d.timeline().isEmpty());
        assertTrue(d.recent().isEmpty());
        assertNull(d.latestSummary());
    }

    @Test
    void dashboardAggregatesMoodsStreakAndTimeline() {
        write(alice, TestSupport.TODAY, Mood.HAPPY);
        write(alice, TestSupport.TODAY.minusDays(1), Mood.HAPPY);
        write(alice, TestSupport.TODAY.minusDays(2), Mood.SAD);
        write(alice, TestSupport.TODAY.minusDays(5), Mood.CALM);
        write(alice, TestSupport.TODAY.minusDays(40), Mood.ANGRY); // di luar 30 hari
        write(bob, TestSupport.TODAY, Mood.ANXIOUS);

        DashboardData d = dashboard.load(alice.getId());
        assertEquals(5, d.totalEntries());
        assertEquals(2, d.entriesThisWeek()); // Sen 7 & Sel 8
        assertEquals(3, d.streakDays());
        assertEquals(Mood.HAPPY, d.currentMood());
        assertEquals(Mood.HAPPY, d.dominantMood());
        assertEquals(2L, d.distribution().get(Mood.HAPPY));
        assertEquals(1L, d.distribution().get(Mood.SAD));
        assertFalse(d.distribution().containsKey(Mood.ANGRY));
        assertFalse(d.distribution().containsKey(Mood.ANXIOUS)); // milik bob
        assertEquals(4, d.timeline().size());
        assertTrue(d.timeline().get(0).date().isBefore(d.timeline().get(1).date()));
        assertEquals(5, d.recent().size());
    }

    @Test
    void streakStillCountsWhenTodayIsNotWrittenYetButBreaksOnGap() {
        write(alice, TestSupport.TODAY.minusDays(1), Mood.CALM);
        write(alice, TestSupport.TODAY.minusDays(2), Mood.CALM);
        write(alice, TestSupport.TODAY.minusDays(4), Mood.CALM);
        assertEquals(2, dashboard.load(alice.getId()).streakDays());
    }

    @Test
    void dashboardShowsLatestWeeklySummary() {
        write(alice, TestSupport.TODAY, Mood.CALM);
        weekly.generate(alice.getId(), TestSupport.TODAY, false);
        assertEquals(Mood.CALM, dashboard.load(alice.getId()).latestSummary().getDominantMood());
        assertNull(dashboard.load(bob.getId()).latestSummary());
    }

    @Test
    void dominantOfPicksHighestAndHandlesEmpty() {
        assertNull(DashboardUseCase.dominantOf(new EnumMap<>(Mood.class)));
        Map<Mood, Long> m = new EnumMap<>(Mood.class);
        m.put(Mood.SAD, 3L);
        m.put(Mood.CALM, 1L);
        assertEquals(Mood.SAD, DashboardUseCase.dominantOf(m));
    }

    // ---------------- admin ----------------

    @Test
    void onlyAdminCanListChangeOrDeleteUsers() {
        assertThrows(ForbiddenException.class, () -> admin.listUsers(alice));
        assertThrows(ForbiddenException.class, () -> admin.listUsers(null));
        assertThrows(ForbiddenException.class, () -> admin.changeRole(alice, bob.getId(), Role.ADMIN));
        assertThrows(ForbiddenException.class, () -> admin.deleteUser(alice, bob.getId()));
        assertEquals(Role.USER, users.findById(bob.getId()).orElseThrow().getRole());
    }

    @Test
    void adminListsAccountsWithCountsButNoJournalContent() {
        write(alice, TestSupport.TODAY, Mood.SAD);
        write(alice, TestSupport.TODAY.minusDays(1), Mood.SAD);
        List<UserOverview> list = admin.listUsers(root);
        assertEquals(3, list.size());
        UserOverview a = list.stream().filter(o -> o.user().getUsername().equals("alice")).findFirst().orElseThrow();
        assertEquals(2, a.entryCount());
        assertEquals(Mood.SAD, a.dominantMood());
        assertEquals("alice", list.get(0).user().getUsername()); // urut abjad
    }

    @Test
    void adminChangesRoleOfOthersButNotSelf() {
        assertEquals(Role.ADMIN, admin.changeRole(root, bob.getId(), Role.ADMIN).getRole());
        assertThrows(ValidationException.class, () -> admin.changeRole(root, root.getId(), Role.USER));
        assertThrows(EntityNotFoundException.class, () -> admin.changeRole(root, 999, Role.USER));
    }

    @Test
    void deletingUserCascadesToEntriesSummariesAndPhoto() {
        write(alice, TestSupport.TODAY, Mood.CALM);
        write(bob, TestSupport.TODAY, Mood.CALM);
        weekly.generate(alice.getId(), TestSupport.TODAY, false);
        profile.updatePhoto(alice.getId(), new byte[]{1}, "a.png");

        admin.deleteUser(root, alice.getId());
        assertTrue(users.findById(alice.getId()).isEmpty());
        assertEquals(0, entries.countByUser(alice.getId()));
        assertEquals(1, entries.countByUser(bob.getId()));
        assertEquals(0, summaries.count());
        assertEquals(List.of("/uploads/profile/1.png"), storage.deleted);
        assertThrows(ValidationException.class, () -> admin.deleteUser(root, root.getId()));
        assertThrows(EntityNotFoundException.class, () -> admin.deleteUser(root, 999));
    }

    // ---------------- profile ----------------

    @Test
    void updateProfileChangesNameAndOptionallyPassword() {
        String oldHash = alice.getPasswordHash();
        User same = profile.updateProfile(alice.getId(), "Alice Baru", "");
        assertEquals("Alice Baru", same.getFullName());
        assertEquals(oldHash, same.getPasswordHash());

        User changed = profile.updateProfile(alice.getId(), "Alice Baru", "passwordbaru1");
        assertNotEquals(oldHash, changed.getPasswordHash());
        assertTrue(hasher.matches("passwordbaru1", changed.getPasswordHash()));
    }

    @Test
    void updateProfileValidates() {
        assertThrows(ValidationException.class, () -> profile.updateProfile(alice.getId(), " ", null));
        assertThrows(ValidationException.class, () -> profile.updateProfile(alice.getId(), "Alice", "pendek"));
        assertThrows(EntityNotFoundException.class, () -> profile.updateProfile(999, "Alice", null));
        assertEquals("Alice Wonder", users.findById(alice.getId()).orElseThrow().getFullName());
    }

    @Test
    void photoUploadReplacesAndDeletesOldFile() {
        User first = profile.updatePhoto(alice.getId(), new byte[]{1}, "a.png");
        assertEquals("/uploads/profile/1.png", first.getPhotoPath());
        assertTrue(storage.deleted.isEmpty());

        User second = profile.updatePhoto(alice.getId(), new byte[]{1}, "b.png");
        assertEquals("/uploads/profile/2.png", second.getPhotoPath());
        assertEquals(List.of("/uploads/profile/1.png"), storage.deleted);

        User removed = profile.removePhoto(alice.getId());
        assertNull(removed.getPhotoPath());
        assertEquals(2, storage.deleted.size());
        profile.removePhoto(alice.getId()); // tanpa foto: tidak error
        assertEquals(2, storage.deleted.size());
        assertThrows(EntityNotFoundException.class, () -> profile.updatePhoto(999, new byte[]{1}, "a.png"));
        assertThrows(EntityNotFoundException.class, () -> profile.removePhoto(999));
    }

    @Test
    void helperEntryIsOwnedByCreator() {
        write(alice, TestSupport.TODAY, Mood.CALM);
        JournalEntry e = entries.findAll().get(0);
        assertEquals(alice.getId(), e.getUserId());
    }
}

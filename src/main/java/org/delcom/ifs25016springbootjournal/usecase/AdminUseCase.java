package org.delcom.ifs25016springbootjournal.usecase;

import org.delcom.ifs25016springbootjournal.domain.entity.Role;
import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.domain.exception.EntityNotFoundException;
import org.delcom.ifs25016springbootjournal.domain.exception.ForbiddenException;
import org.delcom.ifs25016springbootjournal.domain.exception.ValidationException;
import org.delcom.ifs25016springbootjournal.domain.model.ViewModels.UserOverview;
import org.delcom.ifs25016springbootjournal.domain.port.IFileStorage;
import org.delcom.ifs25016springbootjournal.domain.repository.IJournalEntryRepository;
import org.delcom.ifs25016springbootjournal.domain.repository.IMoodSummaryRepository;
import org.delcom.ifs25016springbootjournal.domain.repository.IUserRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Fitur admin. Admin melihat daftar akun dan statistik agregat saja; isi jurnal pengguna lain
 * tidak pernah diberikan karena jurnal bersifat pribadi.
 */
public class AdminUseCase {

    private final IUserRepository users;
    private final IJournalEntryRepository entries;
    private final IMoodSummaryRepository summaries;
    private final IFileStorage storage;

    public AdminUseCase(IUserRepository users, IJournalEntryRepository entries,
                        IMoodSummaryRepository summaries, IFileStorage storage) {
        this.users = users;
        this.entries = entries;
        this.summaries = summaries;
        this.storage = storage;
    }

    public List<UserOverview> listUsers(User actor) {
        requireAdmin(actor);
        List<UserOverview> out = new ArrayList<>();
        for (User u : users.findAll()) {
            var distribution = entries.moodDistribution(u.getId(),
                    IJournalEntryRepository.EARLIEST, IJournalEntryRepository.LATEST);
            out.add(new UserOverview(u, entries.countByUser(u.getId()), DashboardUseCase.dominantOf(distribution)));
        }
        out.sort(Comparator.comparing((UserOverview o) -> o.user().getUsername()));
        return out;
    }

    public User changeRole(User actor, int targetId, Role newRole) {
        requireAdmin(actor);
        if (actor.getId() != null && actor.getId() == targetId) {
            throw new ValidationException("Kamu tidak bisa mengubah peranmu sendiri.");
        }
        User target = users.findById(targetId).orElseThrow(() -> new EntityNotFoundException("Akun tidak ditemukan."));
        target.setRole(newRole);
        return users.save(target);
    }

    /** Menghapus akun beserta seluruh jurnal, ringkasan, dan foto profilnya. */
    public void deleteUser(User actor, int targetId) {
        requireAdmin(actor);
        if (actor.getId() != null && actor.getId() == targetId) {
            throw new ValidationException("Kamu tidak bisa menghapus akunmu sendiri.");
        }
        User target = users.findById(targetId).orElseThrow(() -> new EntityNotFoundException("Akun tidak ditemukan."));
        entries.deleteByUserId(targetId);
        summaries.deleteByUserId(targetId);
        users.deleteById(targetId);
        if (target.getPhotoPath() != null) {
            storage.delete(target.getPhotoPath());
        }
    }

    private static void requireAdmin(User actor) {
        if (actor == null || !actor.isAdmin()) {
            throw new ForbiddenException("Fitur ini hanya untuk admin.");
        }
    }
}

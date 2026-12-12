package org.delcom.ifs25016springbootjournal.adapter.repository.inmemory;

import org.delcom.ifs25016springbootjournal.domain.entity.User;
import org.delcom.ifs25016springbootjournal.domain.repository.IUserRepository;

import java.util.Optional;

public class InMemoryUserRepository extends InMemoryRepository<User> implements IUserRepository {

    public InMemoryUserRepository() {
        super(User::getId, User::setId);
    }

    @Override
    protected User copy(User s) {
        User u = new User(s.getUsername(), s.getPasswordHash(), s.getFullName(), s.getRole(), s.getCreatedAt());
        u.setId(s.getId());
        u.setPhotoPath(s.getPhotoPath());
        u.setReminderEnabled(s.isReminderEnabled());
        u.setReminderTime(s.getReminderTime());
        return u;
    }

    @Override
    public Optional<User> findByUsername(String username) {
        return snapshot().stream().filter(u -> u.getUsername().equals(username)).findFirst();
    }
}

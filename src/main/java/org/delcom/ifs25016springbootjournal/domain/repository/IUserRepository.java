package org.delcom.ifs25016springbootjournal.domain.repository;

import org.delcom.ifs25016springbootjournal.domain.entity.User;

import java.util.Optional;

public interface IUserRepository extends IRepository<User, Integer> {

    /** Pencarian username (sudah dinormalisasi huruf kecil oleh use case). */
    Optional<User> findByUsername(String username);
}

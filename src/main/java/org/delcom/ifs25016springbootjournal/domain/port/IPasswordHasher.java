package org.delcom.ifs25016springbootjournal.domain.port;

/** Port hashing password. Implementasi memakai BCrypt (salted) di layer framework. */
public interface IPasswordHasher {

    String hash(String rawPassword);

    boolean matches(String rawPassword, String hash);
}

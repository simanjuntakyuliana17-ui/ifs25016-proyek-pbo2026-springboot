package org.delcom.ifs25016springbootjournal.domain.exception;

/** Akar semua error bisnis. Pesannya aman ditampilkan langsung ke pengguna. */
public class DomainException extends RuntimeException {

    public DomainException(String message) {
        super(message);
    }

    public DomainException(String message, Throwable cause) {
        super(message, cause);
    }
}

package org.delcom.ifs25016springbootjournal.domain.exception;

/** Input pengguna tidak memenuhi aturan bisnis. */
public class ValidationException extends DomainException {

    public ValidationException(String message) {
        super(message);
    }
}

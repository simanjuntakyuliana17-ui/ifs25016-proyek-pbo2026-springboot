package org.delcom.ifs25016springbootjournal.domain.exception;

/** Pengguna tidak berhak melakukan aksi (mis. USER membuka fitur ADMIN). */
public class ForbiddenException extends DomainException {

    public ForbiddenException(String message) {
        super(message);
    }
}

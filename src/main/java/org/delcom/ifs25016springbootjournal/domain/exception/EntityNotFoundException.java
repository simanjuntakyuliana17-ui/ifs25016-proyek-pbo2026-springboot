package org.delcom.ifs25016springbootjournal.domain.exception;

/** Data tidak ada, atau bukan milik pengguna yang meminta (sengaja tidak dibedakan). */
public class EntityNotFoundException extends DomainException {

    public EntityNotFoundException(String message) {
        super(message);
    }
}

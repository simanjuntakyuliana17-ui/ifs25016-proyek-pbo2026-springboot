package org.delcom.ifs25016springbootjournal.domain.exception;

/** Kegagalan penyimpanan data (mis. SQLException dibungkus agar layer atas tidak bergantung pada JDBC). */
public class PersistenceException extends DomainException {

    public PersistenceException(String message, Throwable cause) {
        super(message, cause);
    }
}

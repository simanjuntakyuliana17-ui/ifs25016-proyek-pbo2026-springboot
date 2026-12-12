package org.delcom.ifs25016springbootjournal.domain.exception;

/** Layanan AI gagal dihubungi atau mengembalikan jawaban yang tidak bisa dipakai. */
public class AiServiceException extends DomainException {

    public AiServiceException(String message) {
        super(message);
    }

    public AiServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}

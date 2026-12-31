package edu.sst.volunteershifthub.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class DuplicateOrganizerProfileEmailException extends RuntimeException {
    public DuplicateOrganizerProfileEmailException(String message) {
        super(message);
    }

    public DuplicateOrganizerProfileEmailException(String message, Throwable cause) {
        super(message, cause);
    }
}

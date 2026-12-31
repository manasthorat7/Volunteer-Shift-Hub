package edu.sst.volunteershifthub.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class VolunteerShiftNotFoundException extends RuntimeException {
    public VolunteerShiftNotFoundException(String message) {
        super(message);
    }
}

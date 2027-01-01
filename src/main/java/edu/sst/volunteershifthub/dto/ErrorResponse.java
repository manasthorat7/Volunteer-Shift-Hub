package edu.sst.volunteershifthub.dto;

import java.util.Map;
import java.util.Collections;
import java.util.TreeMap;

public record ErrorResponse(int status, String message, String path, Map<String, String> errors) {
    public ErrorResponse {
        errors = Collections.unmodifiableMap(new TreeMap<>(errors));
    }
}

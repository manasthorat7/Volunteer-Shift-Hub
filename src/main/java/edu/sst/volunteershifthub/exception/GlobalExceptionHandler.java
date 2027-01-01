package edu.sst.volunteershifthub.exception;

import edu.sst.volunteershifthub.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.InvalidNullException;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final Set<String> FIELDS = Set.of("organizationName", "email", "mission", "causes",
            "title", "description", "causeTags", "ownerId");

    @ExceptionHandler(OrganizerProfileNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleOrganizerProfileNotFound(
            OrganizerProfileNotFoundException ex, HttpServletRequest request) {
        return response(HttpStatus.NOT_FOUND, "Organizer profile not found", request, Map.of());
    }

    @ExceptionHandler(VolunteerShiftNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleVolunteerShiftNotFound(
            VolunteerShiftNotFoundException ex, HttpServletRequest request) {
        return response(HttpStatus.NOT_FOUND, "Volunteer shift not found", request, Map.of());
    }

    @ExceptionHandler(DuplicateOrganizerProfileEmailException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateOrganizerProfileEmail(
            DuplicateOrganizerProfileEmailException ex, HttpServletRequest request) {
        return response(HttpStatus.CONFLICT, "Email already exists", request, Map.of());
    }

    @ExceptionHandler(InvalidRequestException.class)
    public ResponseEntity<ErrorResponse> handleInvalidRequest(InvalidRequestException ex, HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, "Invalid request", request, Map.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleBodyValidation(
            MethodArgumentNotValidException ex, HttpServletRequest request) {
        Map<String, String> errors = new TreeMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            add(errors, error.getField(), error.getDefaultMessage());
        }
        return response(HttpStatus.BAD_REQUEST, "Request body validation failed", request, errors);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleParameterValidation(
            ConstraintViolationException ex, HttpServletRequest request) {
        Map<String, String> errors = new TreeMap<>();
        ex.getConstraintViolations().forEach(violation -> {
            String name = null;
            for (var node : violation.getPropertyPath()) name = node.getName();
            if (name != null) add(errors, name, violation.getMessage());
        });
        return response(HttpStatus.BAD_REQUEST, "Request parameter validation failed", request, errors);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> handleParameterValidation(
            HandlerMethodValidationException ex, HttpServletRequest request) {
        if (ex.isForReturnValue()) return internal(ex, request);
        Map<String, String> errors = new TreeMap<>();
        ex.getParameterValidationResults().forEach(result -> {
            var parameter = result.getMethodParameter();
            if (parameter.hasParameterAnnotation(RequestBody.class) && result instanceof ParameterErrors body) {
                for (FieldError error : body.getFieldErrors())
                    add(errors, error.getField(), error.getDefaultMessage());
                return;
            }
            var path = parameter.getParameterAnnotation(org.springframework.web.bind.annotation.PathVariable.class);
            var query = parameter.getParameterAnnotation(org.springframework.web.bind.annotation.RequestParam.class);
            String name = parameter.getParameterName();
            if (path != null && !path.name().isEmpty()) name = path.name();
            else if (path != null && !path.value().isEmpty()) name = path.value();
            else if (query != null && !query.name().isEmpty()) name = query.name();
            else if (query != null && !query.value().isEmpty()) name = query.value();
            if (name != null) {
                for (MessageSourceResolvable error : result.getResolvableErrors())
                    add(errors, name, error.getDefaultMessage());
            }
        });
        boolean bodyOnly = !ex.getParameterValidationResults().isEmpty()
                && ex.getParameterValidationResults().stream()
                        .allMatch(result -> result.getMethodParameter().hasParameterAnnotation(RequestBody.class));
        return response(HttpStatus.BAD_REQUEST, bodyOnly ? "Request body validation failed"
                : "Request parameter validation failed", request, errors);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class})
    public ResponseEntity<ErrorResponse> handleMalformedRequest(Exception ex, HttpServletRequest request) {
        Map<String, String> errors = new TreeMap<>();
        if (ex instanceof MethodArgumentTypeMismatchException mismatch) {
            errors.put(mismatch.getName(), "Invalid parameter type");
        } else if (ex instanceof MissingServletRequestParameterException missing) {
            errors.put(missing.getParameterName(), "Parameter is required");
        } else {
            for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
                if (cause instanceof JacksonException jackson) {
                    StringBuilder field = new StringBuilder();
                    for (var reference : jackson.getPath()) {
                        String name = reference.getPropertyName();
                        if (name != null && FIELDS.contains(name)) {
                            if (!field.isEmpty()) field.append('.');
                            field.append(name);
                        } else if (reference.getIndex() >= 0 && !field.isEmpty()) {
                            field.append('[').append(reference.getIndex()).append(']');
                        }
                    }
                    if (field.isEmpty() && jackson instanceof InvalidNullException invalid
                            && invalid.getPropertyName() != null
                            && FIELDS.contains(invalid.getPropertyName().getSimpleName())) {
                        field.append(invalid.getPropertyName().getSimpleName());
                    }
                    if (!field.isEmpty()) errors.put(field.toString(),
                            jackson instanceof InvalidNullException ? "Must not be null" : "Invalid field type");
                    break;
                }
            }
        }
        return response(HttpStatus.BAD_REQUEST, "Invalid request", request, errors);
    }

    @ExceptionHandler({HttpRequestMethodNotSupportedException.class, HttpMediaTypeNotSupportedException.class,
            HttpMediaTypeNotAcceptableException.class, NoHandlerFoundException.class, NoResourceFoundException.class})
    public ResponseEntity<ErrorResponse> handleFrameworkError(Exception ex, HttpServletRequest request) {
        return frameworkResponse((org.springframework.web.ErrorResponse) ex, ex, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> catchAll(Exception ex, HttpServletRequest request) {
        if (ex instanceof org.springframework.web.ErrorResponse framework) {
            return frameworkResponse(framework, ex, request);
        }
        return internal(ex, request);
    }

    private ResponseEntity<ErrorResponse> frameworkResponse(org.springframework.web.ErrorResponse framework,
            Exception ex, HttpServletRequest request) {
        HttpStatusCode status = framework.getStatusCode();
        if (status.is5xxServerError()) return internal(ex, request);
        HttpHeaders headers = new HttpHeaders();
        headers.putAll(framework.getHeaders());
        HttpStatus known = HttpStatus.resolve(status.value());
        String message = known == null ? "Request failed" : known.getReasonPhrase();
        // An unacceptable representation cannot carry a JSON body.
        if (status.value() == 406 || !acceptsJson(request)) return new ResponseEntity<>(null, headers, status);
        return new ResponseEntity<>(new ErrorResponse(status.value(), message, request.getRequestURI(), Map.of()),
                headers, status);
    }

    private ResponseEntity<ErrorResponse> internal(Exception ex, HttpServletRequest request) {
        log.error("Unexpected request failure", ex);
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error", request, Map.of());
    }

    private static void add(Map<String, String> errors, String field, String message) {
        String safe = message == null ? "Invalid value" : message;
        errors.merge(field, safe, (a, b) -> a.compareTo(b) <= 0 ? a : b);
    }

    private static ResponseEntity<ErrorResponse> response(HttpStatus status, String message,
            HttpServletRequest request, Map<String, String> errors) {
        if (!acceptsJson(request)) return ResponseEntity.status(status).build();
        return ResponseEntity.status(status).body(new ErrorResponse(status.value(), message, request.getRequestURI(), errors));
    }

    private static boolean acceptsJson(HttpServletRequest request) {
        var accept = request.getHeader(HttpHeaders.ACCEPT);
        if (accept == null || accept.isBlank()) return true;
        try {
            return MediaType.parseMediaTypes(accept).stream().anyMatch(type ->
                    type.getQualityValue() > 0 && (type.isCompatibleWith(MediaType.APPLICATION_JSON)
                            || (type.getType().equalsIgnoreCase("application") && type.getSubtype().endsWith("+json"))));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}

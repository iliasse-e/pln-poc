package com.pln.backend.web;

import com.pln.backend.service.StorageException;
import com.pln.backend.web.dto.ApiError;
import com.pln.backend.web.exception.BadRequestException;
import com.pln.backend.web.exception.PiecesIncompletesException;
import com.pln.backend.web.exception.ResourceNotFoundException;
import com.pln.backend.web.exception.SeparationDesTachesException;
import com.pln.backend.web.exception.TransitionInterditeException;
import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(TransitionInterditeException.class)
    ResponseEntity<ApiError> transitionInterdite(TransitionInterditeException exception) {
        return error(HttpStatus.CONFLICT, exception.getMessage(), List.of());
    }

    @ExceptionHandler(PiecesIncompletesException.class)
    ResponseEntity<ApiError> piecesIncompletes(PiecesIncompletesException exception) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, exception.getMessage(), exception.getPiecesManquantes());
    }

    @ExceptionHandler(SeparationDesTachesException.class)
    ResponseEntity<ApiError> separationDesTaches(SeparationDesTachesException exception) {
        return error(HttpStatus.FORBIDDEN, exception.getMessage(), List.of());
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    ResponseEntity<ApiError> resourceNotFound(ResourceNotFoundException exception) {
        return error(HttpStatus.NOT_FOUND, exception.getMessage(), List.of());
    }

    @ExceptionHandler(BadRequestException.class)
    ResponseEntity<ApiError> badRequest(BadRequestException exception) {
        return error(HttpStatus.BAD_REQUEST, exception.getMessage(), List.of());
    }

    @ExceptionHandler({
            MethodArgumentNotValidException.class,
            ConstraintViolationException.class,
            HttpMessageNotReadableException.class,
            MissingServletRequestPartException.class,
            MissingServletRequestParameterException.class,
            MaxUploadSizeExceededException.class
    })
    ResponseEntity<ApiError> invalidRequest(Exception exception) {
        if (exception instanceof MethodArgumentNotValidException validationException) {
            List<String> details = validationException.getBindingResult().getFieldErrors().stream()
                    .map(fieldError -> fieldError.getField() + " : " + fieldError.getDefaultMessage())
                    .toList();
            return error(HttpStatus.BAD_REQUEST, "La requête est invalide", details);
        }
        return error(HttpStatus.BAD_REQUEST, exception.getMessage(), List.of());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError> dataConflict(DataIntegrityViolationException exception) {
        return error(HttpStatus.CONFLICT, "La ressource entre en conflit avec les données existantes", List.of());
    }

    @ExceptionHandler(StorageException.class)
    ResponseEntity<ApiError> storageFailure(StorageException exception) {
        LOGGER.error("Erreur de stockage de document", exception);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "Échec du stockage du document", List.of());
    }

    private ResponseEntity<ApiError> error(HttpStatus status, String message, List<String> details) {
        return ResponseEntity.status(status)
                .body(new ApiError(Instant.now(), status.value(), status.getReasonPhrase(), message, details));
    }
}

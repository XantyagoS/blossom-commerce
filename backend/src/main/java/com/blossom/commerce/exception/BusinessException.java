package com.blossom.commerce.exception;

import org.springframework.http.HttpStatus;

/**
 * Violación de una regla de negocio. Cada subclase decide el código HTTP.
 */
public class BusinessException extends RuntimeException {

    private final HttpStatus status;

    public BusinessException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public BusinessException(String message) {
        this(HttpStatus.UNPROCESSABLE_ENTITY, message);
    }

    public HttpStatus getStatus() {
        return status;
    }
}

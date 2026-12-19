package com.restaurant.saas_backend.exception;

public class DuplicateResourceException extends ApplicationException {
    public DuplicateResourceException(String message) {
        super(message);
    }
    public DuplicateResourceException(String message, Throwable cause) {
        super(message, cause);
    }
}

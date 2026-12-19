package com.restaurant.saas_backend.exception;

public class DatabaseOperationException extends ApplicationException{

    public DatabaseOperationException(String message) {
        super(message);
    }

    public DatabaseOperationException(String message, Throwable cause) {
        super(message, cause);
    }
}

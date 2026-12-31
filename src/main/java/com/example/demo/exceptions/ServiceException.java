package com.example.demo.exceptions;

import org.springframework.http.HttpStatus;

public abstract class ServiceException extends RuntimeException {

    private final HttpStatus status;

    protected ServiceException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    protected ServiceException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}

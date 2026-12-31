package com.example.demo.exceptions;

import org.springframework.http.HttpStatus;

public class TooManyRequestsException extends ServiceException {

    private final long retryAfterSeconds;

    public TooManyRequestsException(String message) {
        this(message, 0L);
    }

    public TooManyRequestsException(String message, long retryAfterSeconds) {
        super(HttpStatus.TOO_MANY_REQUESTS, message);
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}

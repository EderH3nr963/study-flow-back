package com.example.demo.exceptions;

import org.springframework.http.HttpStatus;

public class TooManyRequestsException extends ServiceException {

    public TooManyRequestsException(String message) {
        super(HttpStatus.TOO_MANY_REQUESTS, message);
    }
}

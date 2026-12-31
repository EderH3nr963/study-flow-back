package com.example.demo.exceptions;

import org.springframework.http.HttpStatus;

public class InternalServiceException extends ServiceException {

    public InternalServiceException(String message, Throwable cause) {
        super(HttpStatus.INTERNAL_SERVER_ERROR, message, cause);
    }
}

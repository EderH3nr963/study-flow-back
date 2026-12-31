package com.example.demo.exceptions;

import org.springframework.http.HttpStatus;

public class BusinessException extends ServiceException {

    public BusinessException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}

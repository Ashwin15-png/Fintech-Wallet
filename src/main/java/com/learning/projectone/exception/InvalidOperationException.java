package com.learning.projectone.exception;

import org.springframework.http.HttpStatus;

public class InvalidOperationException extends FinWalletException {
    public InvalidOperationException(String message) {
        super(message, HttpStatus.BAD_REQUEST, "INVALID_OPERATION");
    }
}


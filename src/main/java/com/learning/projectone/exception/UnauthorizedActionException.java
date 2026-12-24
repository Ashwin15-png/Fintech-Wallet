package com.learning.projectone.exception;

import org.springframework.http.HttpStatus;

public class UnauthorizedActionException extends FinWalletException {
    public UnauthorizedActionException(String message) {
        super(message, HttpStatus.FORBIDDEN, "UNAUTHORIZED_ACTION");
    }
}


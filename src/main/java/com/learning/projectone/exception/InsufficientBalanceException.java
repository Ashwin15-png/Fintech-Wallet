package com.learning.projectone.exception;

import org.springframework.http.HttpStatus;

public class InsufficientBalanceException extends FinWalletException {
    public InsufficientBalanceException(String message) {
        super(message, HttpStatus.BAD_REQUEST, "INSUFFICIENT_BALANCE");
    }
}


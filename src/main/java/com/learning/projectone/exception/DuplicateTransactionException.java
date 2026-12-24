package com.learning.projectone.exception;

import org.springframework.http.HttpStatus;

public class DuplicateTransactionException extends FinWalletException {
    public DuplicateTransactionException(String message) {
        super(message, HttpStatus.CONFLICT, "DUPLICATE_TRANSACTION");
    }
}


package com.learning.projectone.exception;

import org.springframework.http.HttpStatus;

public class DemoModeDisabledException extends FinWalletException {
    public DemoModeDisabledException(String message) {
        super(message, HttpStatus.FORBIDDEN, "DEMO_MODE_DISABLED");
    }
}


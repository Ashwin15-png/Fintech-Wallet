package com.learning.projectone.util;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

public final class ReferenceGenerator {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private ReferenceGenerator() {
    }

    public static String transactionRef() {
        return "FW-TXN-" + TS_FMT.format(LocalDateTime.now()) + "-" + shortUuid();
    }

    public static String walletNumber(String prefix) {
        int digits = 100000 + RANDOM.nextInt(900000);
        return prefix + "-" + System.currentTimeMillis() % 100000 + "-" + digits;
    }

    public static String qrReference() {
        return "FINWALLET-QR-" + TS_FMT.format(LocalDateTime.now()) + "-" + shortUuid();
    }

    public static String ledgerBatchRef() {
        return "FW-LDG-" + shortUuid();
    }

    private static String shortUuid() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }
}


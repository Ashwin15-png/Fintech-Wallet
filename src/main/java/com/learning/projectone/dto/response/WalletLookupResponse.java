package com.learning.projectone.dto.response;

public record WalletLookupResponse(
        Long userId,
        String fullName,
        String email,
        String mainWalletNumber
) {
}


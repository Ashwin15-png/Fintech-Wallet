package com.learning.projectone.dto.response;

import com.learning.projectone.enums.AccountStatus;
import com.learning.projectone.enums.Role;

import java.time.Instant;

public record UserProfileResponse(
        Long id,
        String fullName,
        String email,
        String phone,
        Role role,
        AccountStatus status,
        Instant createdAt
) {
}


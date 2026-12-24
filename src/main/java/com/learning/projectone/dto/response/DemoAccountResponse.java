package com.learning.projectone.dto.response;

import com.learning.projectone.enums.Role;

public record DemoAccountResponse(
        String fullName,
        String email,
        String password,
        Role role,
        String label
) {
}


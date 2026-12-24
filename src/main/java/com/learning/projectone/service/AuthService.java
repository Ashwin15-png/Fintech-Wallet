package com.learning.projectone.service;

import com.learning.projectone.dto.request.LoginRequest;
import com.learning.projectone.dto.request.RegisterRequest;
import com.learning.projectone.dto.request.UpdateProfileRequest;
import com.learning.projectone.dto.response.AuthResponse;
import com.learning.projectone.dto.response.UserProfileResponse;
import com.learning.projectone.entity.User;

public interface AuthService {

    AuthResponse register(RegisterRequest request);

    AuthResponse login(LoginRequest request);

    UserProfileResponse getProfile(Long userId);

    UserProfileResponse updateProfile(Long userId, UpdateProfileRequest request);

    User getUserEntity(Long userId);
}


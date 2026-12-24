package com.learning.projectone.service.impl;

import com.learning.projectone.dto.request.LoginRequest;
import com.learning.projectone.dto.request.RegisterRequest;
import com.learning.projectone.dto.request.UpdateProfileRequest;
import com.learning.projectone.dto.response.AuthResponse;
import com.learning.projectone.dto.response.UserProfileResponse;
import com.learning.projectone.entity.User;
import com.learning.projectone.enums.AccountStatus;
import com.learning.projectone.enums.Role;
import com.learning.projectone.exception.InvalidOperationException;
import com.learning.projectone.exception.ResourceNotFoundException;
import com.learning.projectone.repository.UserRepository;
import com.learning.projectone.security.JwtTokenProvider;
import com.learning.projectone.security.UserPrincipal;
import com.learning.projectone.service.AuthService;
import com.learning.projectone.service.SavingsService;
import com.learning.projectone.service.WalletService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final WalletService walletService;
    private final SavingsService savingsService;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthServiceImpl(
            UserRepository userRepository,
            WalletService walletService,
            SavingsService savingsService,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtTokenProvider jwtTokenProvider) {
        this.userRepository = userRepository;
        this.walletService = walletService;
        this.savingsService = savingsService;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Override
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new InvalidOperationException("An account with email " + normalizedEmail + " already exists");
        }
        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPhone(request.phone() != null ? request.phone().trim() : null);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.USER);
        user.setStatus(AccountStatus.ACTIVE);
        User saved = userRepository.save(user);
        walletService.createDefaultWalletsForUser(saved);
        savingsService.createDefaultRuleForUser(saved);

        UserPrincipal principal = new UserPrincipal(saved);
        String token = jwtTokenProvider.generateToken(principal);
        return new AuthResponse(token, "Bearer", jwtTokenProvider.getExpirationMs(), toProfile(saved));
    }

    @Override
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
        );
        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        User user = getUserEntity(principal.getId());
        String token = jwtTokenProvider.generateToken(principal);
        return new AuthResponse(token, "Bearer", jwtTokenProvider.getExpirationMs(), toProfile(user));
    }

    @Override
    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(Long userId) {
        return toProfile(getUserEntity(userId));
    }

    @Override
    @Transactional
    public UserProfileResponse updateProfile(Long userId, UpdateProfileRequest request) {
        User user = getUserEntity(userId);
        user.setFullName(request.fullName().trim());
        user.setPhone(request.phone() != null ? request.phone().trim() : null);
        return toProfile(userRepository.save(user));
    }

    @Override
    @Transactional(readOnly = true)
    public User getUserEntity(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
    }

    public static UserProfileResponse toProfile(User user) {
        return new UserProfileResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole(),
                user.getStatus(),
                user.getCreatedAt()
        );
    }
}


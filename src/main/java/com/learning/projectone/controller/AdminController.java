package com.learning.projectone.controller;

import com.learning.projectone.dto.response.AdminOverviewResponse;
import com.learning.projectone.dto.response.TransactionResponse;
import com.learning.projectone.security.UserPrincipal;
import com.learning.projectone.service.AdminService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/overview")
    public ResponseEntity<AdminOverviewResponse> getOverview() {
        return ResponseEntity.ok(adminService.getAdminOverview());
    }

    @PostMapping("/risk/{transactionReference}/review")
    public ResponseEntity<TransactionResponse> reviewRiskAlert(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String transactionReference) {
        return ResponseEntity.ok(
                adminService.reviewRiskAlert(principal.getId(), principal.getEmail(), transactionReference));
    }
}


package com.learning.projectone.controller;

import com.learning.projectone.dto.request.SavingsTransferRequest;
import com.learning.projectone.dto.request.UpdateSavingsRuleRequest;
import com.learning.projectone.dto.response.SavingsOverviewResponse;
import com.learning.projectone.dto.response.SavingsRuleResponse;
import com.learning.projectone.dto.response.TransactionResponse;
import com.learning.projectone.security.UserPrincipal;
import com.learning.projectone.service.SavingsService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/savings")
public class SavingsController {

    private final SavingsService savingsService;

    public SavingsController(SavingsService savingsService) {
        this.savingsService = savingsService;
    }

    @GetMapping
    public ResponseEntity<SavingsOverviewResponse> getOverview(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(savingsService.getOverview(principal.getId()));
    }

    @PutMapping("/rule")
    public ResponseEntity<SavingsRuleResponse> updateRule(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UpdateSavingsRuleRequest request) {
        return ResponseEntity.ok(savingsService.updateRule(principal.getId(), request));
    }

    @PostMapping("/deposit")
    public ResponseEntity<TransactionResponse> deposit(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody SavingsTransferRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(savingsService.depositToSavings(principal.getId(), request));
    }

    @PostMapping("/withdraw")
    public ResponseEntity<TransactionResponse> withdraw(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody SavingsTransferRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(savingsService.withdrawFromSavings(principal.getId(), request));
    }

    @PostMapping("/simulate-scheduled")
    public ResponseEntity<TransactionResponse> simulateScheduledNow(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(savingsService.executeScheduledSavingsNow(principal.getId()));
    }
}


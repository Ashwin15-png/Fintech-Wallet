package com.learning.projectone.controller;

import com.learning.projectone.dto.request.CreateRecurringPaymentRequest;
import com.learning.projectone.dto.response.RecurringPaymentResponse;
import com.learning.projectone.dto.response.TransactionResponse;
import com.learning.projectone.security.UserPrincipal;
import com.learning.projectone.service.RecurringPaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/recurring-payments")
public class RecurringPaymentController {

    private final RecurringPaymentService recurringPaymentService;

    public RecurringPaymentController(RecurringPaymentService recurringPaymentService) {
        this.recurringPaymentService = recurringPaymentService;
    }

    @GetMapping
    public ResponseEntity<List<RecurringPaymentResponse>> listSchedules(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(recurringPaymentService.getUserSchedules(principal.getId()));
    }

    @PostMapping
    public ResponseEntity<RecurringPaymentResponse> createSchedule(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateRecurringPaymentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(recurringPaymentService.createSchedule(principal.getId(), request));
    }

    @PutMapping("/{id}/toggle")
    public ResponseEntity<RecurringPaymentResponse> toggleSchedule(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @RequestParam boolean active) {
        return ResponseEntity.ok(recurringPaymentService.toggleSchedule(principal.getId(), id, active));
    }

    @PostMapping("/{id}/execute-now")
    public ResponseEntity<TransactionResponse> executeNow(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(recurringPaymentService.executeNow(principal.getId(), id));
    }
}


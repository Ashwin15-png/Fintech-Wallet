package com.learning.projectone.controller;

import com.learning.projectone.dto.request.BillPaymentRequest;
import com.learning.projectone.dto.request.TopUpRequest;
import com.learning.projectone.dto.request.TransferRequest;
import com.learning.projectone.dto.request.WithdrawRequest;
import com.learning.projectone.dto.response.TransactionReceiptResponse;
import com.learning.projectone.dto.response.TransactionResponse;
import com.learning.projectone.enums.TransactionCategory;
import com.learning.projectone.enums.TransactionStatus;
import com.learning.projectone.enums.TransactionType;
import com.learning.projectone.security.UserPrincipal;
import com.learning.projectone.service.TransactionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping("/topup")
    public ResponseEntity<TransactionResponse> topUp(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody TopUpRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(transactionService.topUp(principal.getId(), request));
    }

    @PostMapping("/withdraw")
    public ResponseEntity<TransactionResponse> withdraw(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody WithdrawRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(transactionService.withdraw(principal.getId(), request));
    }

    @PostMapping("/transfer")
    public ResponseEntity<TransactionResponse> transfer(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody TransferRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(transactionService.transfer(principal.getId(), request));
    }

    @PostMapping("/bills")
    public ResponseEntity<TransactionResponse> payBill(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody BillPaymentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(transactionService.payBill(principal.getId(), request));
    }

    @GetMapping
    public ResponseEntity<List<TransactionResponse>> listTransactions(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) TransactionStatus status,
            @RequestParam(required = false) TransactionCategory category) {
        return ResponseEntity.ok(
                transactionService.getUserTransactions(principal.getId(), type, status, category));
    }

    @GetMapping("/{reference}/receipt")
    public ResponseEntity<TransactionReceiptResponse> getReceipt(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String reference) {
        boolean isAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return ResponseEntity.ok(transactionService.getReceipt(principal.getId(), isAdmin, reference));
    }
}


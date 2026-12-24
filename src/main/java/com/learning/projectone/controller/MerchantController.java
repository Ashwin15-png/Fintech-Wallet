package com.learning.projectone.controller;

import com.learning.projectone.dto.request.MerchantPaymentRequest;
import com.learning.projectone.dto.response.MerchantResponse;
import com.learning.projectone.dto.response.TransactionResponse;
import com.learning.projectone.security.UserPrincipal;
import com.learning.projectone.service.MerchantPaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/merchants")
public class MerchantController {

    private final MerchantPaymentService merchantPaymentService;

    public MerchantController(MerchantPaymentService merchantPaymentService) {
        this.merchantPaymentService = merchantPaymentService;
    }

    @GetMapping
    public ResponseEntity<List<MerchantResponse>> listMerchants() {
        return ResponseEntity.ok(merchantPaymentService.listActiveMerchants());
    }

    @PostMapping("/pay")
    public ResponseEntity<TransactionResponse> payMerchant(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody MerchantPaymentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(merchantPaymentService.payMerchant(principal.getId(), request));
    }
}


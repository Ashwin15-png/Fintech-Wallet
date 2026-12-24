package com.learning.projectone.controller;

import com.learning.projectone.dto.request.ConfirmQrRequest;
import com.learning.projectone.dto.request.CreateQrRequest;
import com.learning.projectone.dto.response.QrPaymentResponse;
import com.learning.projectone.security.UserPrincipal;
import com.learning.projectone.service.MerchantPaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/qr")
public class QrPaymentController {

    private final MerchantPaymentService merchantPaymentService;

    public QrPaymentController(MerchantPaymentService merchantPaymentService) {
        this.merchantPaymentService = merchantPaymentService;
    }

    @PostMapping("/generate")
    public ResponseEntity<QrPaymentResponse> generateQr(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateQrRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(merchantPaymentService.generateQrRequest(principal.getId(), request));
    }

    @GetMapping("/{qrReference}")
    public ResponseEntity<QrPaymentResponse> lookupQr(@PathVariable String qrReference) {
        return ResponseEntity.ok(merchantPaymentService.lookupQrRequest(qrReference));
    }

    @GetMapping("/history")
    public ResponseEntity<List<QrPaymentResponse>> recentQrRequests() {
        return ResponseEntity.ok(merchantPaymentService.listRecentQrRequests());
    }

    @PostMapping("/confirm")
    public ResponseEntity<QrPaymentResponse> confirmQr(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ConfirmQrRequest request) {
        return ResponseEntity.ok(merchantPaymentService.confirmQrPayment(principal.getId(), request));
    }
}


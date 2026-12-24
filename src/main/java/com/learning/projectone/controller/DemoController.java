package com.learning.projectone.controller;

import com.learning.projectone.dto.request.DemoActionRequest;
import com.learning.projectone.dto.response.DemoAccountResponse;
import com.learning.projectone.service.DemoSimulationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/demo")
public class DemoController {

    private final DemoSimulationService demoSimulationService;

    public DemoController(DemoSimulationService demoSimulationService) {
        this.demoSimulationService = demoSimulationService;
    }

    @GetMapping("/accounts")
    public ResponseEntity<List<DemoAccountResponse>> getDemoAccounts() {
        return ResponseEntity.ok(demoSimulationService.getDemoAccounts());
    }

    @PostMapping("/salary-credit")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> simulateSalaryCredit(
            @RequestBody(required = false) DemoActionRequest request) {
        return ResponseEntity.ok(demoSimulationService.simulateSalaryCredit(request));
    }

    @PostMapping("/add-balance")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> addMockBalance(
            @RequestBody(required = false) DemoActionRequest request) {
        return ResponseEntity.ok(demoSimulationService.addMockBalance(request));
    }

    @PostMapping("/trigger-payment")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> triggerPayment(
            @RequestBody(required = false) DemoActionRequest request) {
        return ResponseEntity.ok(demoSimulationService.triggerSuccessfulPayment(request));
    }

    @PostMapping("/force-failure")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> forceFailure(
            @RequestBody(required = false) DemoActionRequest request) {
        return ResponseEntity.ok(demoSimulationService.forceFailedTransaction(request));
    }

    @PostMapping("/low-balance-alert")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> triggerLowBalanceAlert(
            @RequestBody(required = false) DemoActionRequest request) {
        return ResponseEntity.ok(demoSimulationService.triggerLowBalanceAlert(request));
    }

    @PostMapping("/merchant-payments")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> generateMerchantPayments(
            @RequestBody(required = false) DemoActionRequest request) {
        return ResponseEntity.ok(demoSimulationService.generateMerchantPayments(request));
    }

    @PostMapping("/simulate-bills")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> simulateBills() {
        return ResponseEntity.ok(demoSimulationService.simulateScheduledBills());
    }

    @PostMapping("/generate-activity")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> generateActivity() {
        return ResponseEntity.ok(demoSimulationService.generateDemoActivity());
    }

    @PostMapping("/reset")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> resetDemo() {
        return ResponseEntity.ok(demoSimulationService.resetDemoData());
    }
}


package com.learning.projectone.controller;

import com.learning.projectone.dto.request.BudgetRequest;
import com.learning.projectone.dto.response.BudgetStatusResponse;
import com.learning.projectone.security.UserPrincipal;
import com.learning.projectone.service.BudgetService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/budgets")
public class BudgetController {

    private final BudgetService budgetService;

    public BudgetController(BudgetService budgetService) {
        this.budgetService = budgetService;
    }

    @GetMapping
    public ResponseEntity<List<BudgetStatusResponse>> listBudgets(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String monthYear) {
        return ResponseEntity.ok(budgetService.getBudgetsForMonth(principal.getId(), monthYear));
    }

    @PostMapping
    public ResponseEntity<BudgetStatusResponse> upsertBudget(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody BudgetRequest request) {
        return ResponseEntity.ok(budgetService.upsertBudget(principal.getId(), request));
    }

    @DeleteMapping("/{budgetId}")
    public ResponseEntity<Void> deleteBudget(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long budgetId) {
        budgetService.deleteBudget(principal.getId(), budgetId);
        return ResponseEntity.noContent().build();
    }
}


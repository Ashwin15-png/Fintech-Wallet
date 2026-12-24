package com.learning.projectone.controller;

import com.learning.projectone.dto.request.CreateGoalRequest;
import com.learning.projectone.dto.request.GoalContributionRequest;
import com.learning.projectone.dto.response.SavingsGoalResponse;
import com.learning.projectone.security.UserPrincipal;
import com.learning.projectone.service.SavingsService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/goals")
public class GoalController {

    private final SavingsService savingsService;

    public GoalController(SavingsService savingsService) {
        this.savingsService = savingsService;
    }

    @GetMapping
    public ResponseEntity<List<SavingsGoalResponse>> listGoals(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(savingsService.getUserGoals(principal.getId()));
    }

    @PostMapping
    public ResponseEntity<SavingsGoalResponse> createGoal(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateGoalRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(savingsService.createGoal(principal.getId(), request));
    }

    @PostMapping("/{goalId}/contribute")
    public ResponseEntity<SavingsGoalResponse> contribute(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long goalId,
            @Valid @RequestBody GoalContributionRequest request) {
        return ResponseEntity.ok(savingsService.contributeToGoal(principal.getId(), goalId, request));
    }

    @DeleteMapping("/{goalId}")
    public ResponseEntity<Void> cancelGoal(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long goalId) {
        savingsService.cancelGoal(principal.getId(), goalId);
        return ResponseEntity.noContent().build();
    }
}


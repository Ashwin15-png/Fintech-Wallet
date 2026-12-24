package com.learning.projectone.controller;

import com.learning.projectone.dto.response.AnalyticsSummaryResponse;
import com.learning.projectone.security.UserPrincipal;
import com.learning.projectone.service.AnalyticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/summary")
    public ResponseEntity<AnalyticsSummaryResponse> summary(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String monthYear) {
        return ResponseEntity.ok(analyticsService.getUserAnalytics(principal.getId(), monthYear));
    }
}


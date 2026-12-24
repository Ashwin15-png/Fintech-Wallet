package com.learning.projectone.service;

import com.learning.projectone.dto.response.AnalyticsSummaryResponse;

public interface AnalyticsService {

    AnalyticsSummaryResponse getUserAnalytics(Long userId, String monthYear);
}


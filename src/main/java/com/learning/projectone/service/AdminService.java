package com.learning.projectone.service;

import com.learning.projectone.dto.response.AdminOverviewResponse;
import com.learning.projectone.dto.response.TransactionResponse;

public interface AdminService {

    AdminOverviewResponse getAdminOverview();

    TransactionResponse reviewRiskAlert(Long adminUserId, String adminEmail, String transactionReference);
}


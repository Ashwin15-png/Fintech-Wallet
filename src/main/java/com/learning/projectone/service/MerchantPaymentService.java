package com.learning.projectone.service;

import com.learning.projectone.dto.request.ConfirmQrRequest;
import com.learning.projectone.dto.request.CreateQrRequest;
import com.learning.projectone.dto.request.MerchantPaymentRequest;
import com.learning.projectone.dto.response.MerchantResponse;
import com.learning.projectone.dto.response.QrPaymentResponse;
import com.learning.projectone.dto.response.TransactionResponse;

import java.util.List;

public interface MerchantPaymentService {

    List<MerchantResponse> listActiveMerchants();

    TransactionResponse payMerchant(Long userId, MerchantPaymentRequest request);

    QrPaymentResponse generateQrRequest(Long userId, CreateQrRequest request);

    QrPaymentResponse lookupQrRequest(String qrReference);

    List<QrPaymentResponse> listRecentQrRequests();

    QrPaymentResponse confirmQrPayment(Long userId, ConfirmQrRequest request);
}


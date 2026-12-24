package com.learning.projectone.repository;

import com.learning.projectone.entity.QrPaymentRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface QrPaymentRequestRepository extends JpaRepository<QrPaymentRequest, Long> {

    Optional<QrPaymentRequest> findByQrReference(String qrReference);

    List<QrPaymentRequest> findTop25ByOrderByCreatedAtDesc();
}


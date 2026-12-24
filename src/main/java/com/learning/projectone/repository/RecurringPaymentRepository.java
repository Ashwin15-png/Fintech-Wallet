package com.learning.projectone.repository;

import com.learning.projectone.entity.RecurringPayment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface RecurringPaymentRepository extends JpaRepository<RecurringPayment, Long> {

    List<RecurringPayment> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<RecurringPayment> findByActiveTrueAndNextRunAtBefore(Instant now);
}


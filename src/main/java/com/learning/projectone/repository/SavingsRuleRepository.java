package com.learning.projectone.repository;

import com.learning.projectone.entity.SavingsRule;
import com.learning.projectone.enums.SavingsFrequency;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SavingsRuleRepository extends JpaRepository<SavingsRule, Long> {

    Optional<SavingsRule> findByUserId(Long userId);

    List<SavingsRule> findByFixedSavingsEnabledTrueAndNextExecutionAtBefore(Instant now);

    List<SavingsRule> findByFixedSavingsEnabledTrueAndFrequency(SavingsFrequency frequency);
}


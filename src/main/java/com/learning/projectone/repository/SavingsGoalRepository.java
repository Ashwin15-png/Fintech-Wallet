package com.learning.projectone.repository;

import com.learning.projectone.entity.SavingsGoal;
import com.learning.projectone.enums.GoalStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SavingsGoalRepository extends JpaRepository<SavingsGoal, Long> {

    List<SavingsGoal> findByUserIdOrderByCreatedAtDesc(Long userId);

    long countByUserIdAndStatus(Long userId, GoalStatus status);

    long countByStatus(GoalStatus status);
}


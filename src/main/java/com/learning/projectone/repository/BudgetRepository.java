package com.learning.projectone.repository;

import com.learning.projectone.entity.Budget;
import com.learning.projectone.enums.TransactionCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BudgetRepository extends JpaRepository<Budget, Long> {

    List<Budget> findByUserIdAndMonthYearOrderByCategoryAsc(Long userId, String monthYear);

    Optional<Budget> findByUserIdAndCategoryAndMonthYear(
            Long userId, TransactionCategory category, String monthYear);
}


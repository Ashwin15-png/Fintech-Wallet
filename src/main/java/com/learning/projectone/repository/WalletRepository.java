package com.learning.projectone.repository;

import com.learning.projectone.entity.Wallet;
import com.learning.projectone.enums.WalletStatus;
import com.learning.projectone.enums.WalletType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface WalletRepository extends JpaRepository<Wallet, Long> {

    List<Wallet> findByUserIdOrderByWalletTypeAsc(Long userId);

    Optional<Wallet> findByUserIdAndWalletType(Long userId, WalletType walletType);

    Optional<Wallet> findByWalletNumber(String walletNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM Wallet w WHERE w.id = :id")
    Optional<Wallet> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM Wallet w WHERE w.user.id = :userId AND w.walletType = :walletType")
    Optional<Wallet> findByUserIdAndWalletTypeForUpdate(
            @Param("userId") Long userId,
            @Param("walletType") WalletType walletType);

    @Query("SELECT COALESCE(SUM(w.balance), 0) FROM Wallet w")
    BigDecimal sumAllBalances();

    @Query("SELECT COALESCE(SUM(w.balance), 0) FROM Wallet w WHERE w.walletType = :walletType")
    BigDecimal sumBalancesByType(@Param("walletType") WalletType walletType);

    long countByStatus(WalletStatus status);
}


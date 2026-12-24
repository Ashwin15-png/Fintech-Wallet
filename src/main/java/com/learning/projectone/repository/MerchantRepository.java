package com.learning.projectone.repository;

import com.learning.projectone.entity.Merchant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MerchantRepository extends JpaRepository<Merchant, Long> {

    Optional<Merchant> findByMerchantCodeIgnoreCase(String merchantCode);

    List<Merchant> findByActiveTrueOrderByNameAsc();
}


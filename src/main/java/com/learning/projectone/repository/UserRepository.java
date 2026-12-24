package com.learning.projectone.repository;

import com.learning.projectone.entity.User;
import com.learning.projectone.enums.AccountStatus;
import com.learning.projectone.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<User> findByRole(Role role);

    long countByStatus(AccountStatus status);
}


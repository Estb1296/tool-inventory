package com.restaurant.saas_backend.repository;

import com.restaurant.saas_backend.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User,Long> {

    Optional<User> findByEmployeeNumber(String employeeNumber);
    Optional<User> findByBadgeNumber(String badgeNumber);
    boolean existsByEmployeeNumber(String employeeNumber);
    boolean existsByBadgeNumber(String badgeNumber);
    boolean existsByEmail(String email);
}

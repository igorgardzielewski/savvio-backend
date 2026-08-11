package com.savvio.savvio.repository;

import com.savvio.savvio.model.Budget;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BudgetRepository extends JpaRepository<Budget, Long> {

    @Query(value = "SELECT b.* FROM budget b " +
            "INNER JOIN transaction t ON t.budget_id = b.id " +
            "WHERE t.id = :transactionId", nativeQuery = true)
    Optional<Budget> findByTransactionId(@Param("transactionId") Long transactionId);

    @Query(value = "SELECT b.* FROM budget b " +
            "WHERE b.user_id = :userId " +
            "ORDER BY b.date_start DESC", nativeQuery = true)
    List<Budget> findAllByUserIdOrderByDateStartDesc(@Param("userId") Long userId);
}


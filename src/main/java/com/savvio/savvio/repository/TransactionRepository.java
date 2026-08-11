package com.savvio.savvio.repository;

import com.savvio.savvio.model.Transaction;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    @Query("SELECT t FROM Transaction t WHERE t.budgetCategory.id IN (SELECT bc.id FROM BudgetCategory bc WHERE bc.id = :budgetCategoryId)")
    List<Transaction> findAllByBudgetCategoryId(@Param("budgetCategoryId") Long budgetCategoryId);

    @Query(value = "SELECT * FROM transaction t WHERE t.budget_id = :budgetId ORDER BY t.transaction_date DESC, t.transaction_time DESC LIMIT 3", nativeQuery = true)
    List<Transaction> findTop3ByBudgetIdOrderByDateDesc(@Param("budgetId") Long budgetId);

    @Query(value = "SELECT * FROM transaction t WHERE t.budget_id = :budgetId ORDER BY t.transaction_date DESC, t.transaction_time DESC", nativeQuery = true)
    List<Transaction> findAllByBudgetIdOrderByDateDesc(@Param("budgetId") Long budgetId);

    @Query(value = "SELECT t.* FROM transaction t " +
            "INNER JOIN budget b ON t.budget_id = b.id " +
            "WHERE b.user_id = :userId " +
            "ORDER BY t.transaction_date DESC, t.transaction_time DESC", nativeQuery = true)
    List<Transaction> findAllByUserIdOrderByDateDesc(@Param("userId") Long userId);

    @Query(value = "SELECT t.* FROM transaction t " +
            "INNER JOIN budget b ON t.budget_id = b.id " +
            "WHERE b.user_id = :userId " +
            "ORDER BY t.transaction_date DESC, t.transaction_time DESC LIMIT 3", nativeQuery = true)
    List<Transaction> findTop3ByUserIdOrderByDateDesc(@Param("userId") Long userId);

}
package com.savvio.savvio.repository;

import com.savvio.savvio.model.GoalHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GoalHistoryRepository extends JpaRepository<GoalHistory, Long> {
    List<GoalHistory> findByGoalIdOrderByCreatedAtDesc(Long goalId);
}

package com.savvio.savvio.repository;

import com.savvio.savvio.model.SavvioUser;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<SavvioUser, Long> {
    Optional<SavvioUser> findByEmail(String email);

    Optional<SavvioUser> findByGoogleId(String googleId);

    boolean existsByEmail(String email);

    @EntityGraph(attributePaths = { "allBudgets", "currentBudget" })
    Optional<SavvioUser> findWithBudgetsById(Long id);

    Optional<SavvioUser> findByStripeCustomerId(String stripeCustomerId);
}

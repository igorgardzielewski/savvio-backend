package com.savvio.savvio.repository;

import com.savvio.savvio.model.Subscription;
import com.savvio.savvio.model.SubscriptionPeriod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface SubscriptionRepostiory extends JpaRepository<Subscription, Long> {
    List<Subscription> findAllByUserId(Long userId);

    List<Subscription> findAllByPaymentDateAndPeriodNot(LocalDate paymentDate, SubscriptionPeriod period);
}

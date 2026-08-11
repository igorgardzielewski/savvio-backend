package com.savvio.savvio.scheduler;

import com.savvio.savvio.model.*;
import com.savvio.savvio.repository.BudgetRepository;
import com.savvio.savvio.repository.SubscriptionRepostiory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Date;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class SubscriptionScheduler {

    private final SubscriptionRepostiory subscriptionRepostiory;
    private final BudgetRepository budgetRepository;

    @Scheduled(cron = "0 0 0 * * *")
    @Transactional
    public void processSubscriptionPayments() {
        LocalDate today = LocalDate.now();
        log.info("Processing subscription payments for date: {}", today);

        List<Subscription> dueSubscriptions = subscriptionRepostiory
                .findAllByPaymentDateAndPeriodNot(today, SubscriptionPeriod.ONE_TIME);

        log.info("Found {} subscriptions due for payment", dueSubscriptions.size());

        for (Subscription subscription : dueSubscriptions) {
            try {
                processSubscription(subscription);
            } catch (Exception e) {
                log.error("Error processing subscription {}: {}", subscription.getId(), e.getMessage());
            }
        }
    }

    private void processSubscription(Subscription subscription) {
        SavvioUser user = subscription.getUser();
        Budget currentBudget = user.getCurrentBudget();

        if (currentBudget != null) {
            LocalDate budgetStart = convertToLocalDate(currentBudget.getDateStart());
            LocalDate budgetEnd = convertToLocalDate(currentBudget.getDateEnd());
            LocalDate paymentDate = subscription.getPaymentDate();

            if (!paymentDate.isBefore(budgetStart) && !paymentDate.isAfter(budgetEnd)) {
                createTransactionForSubscription(subscription, currentBudget);
                log.info("Created transaction for subscription {} (user: {})",
                        subscription.getId(), user.getId());
            }
        }

        LocalDate nextPaymentDate = calculateNextPaymentDate(subscription);
        subscription.setPaymentDate(nextPaymentDate);
        subscriptionRepostiory.save(subscription);

        log.info("Updated subscription {} next payment date to: {}",
                subscription.getId(), nextPaymentDate);
    }

    private void createTransactionForSubscription(Subscription subscription, Budget budget) {
        Transaction transaction = Transaction.builder()
                .amount(subscription.getPrice())
                .transactionDate(subscription.getPaymentDate())
                .transactionTime(LocalTime.now())
                .type(TransactionType.SUBSCRIPTION)
                .shop(subscription.getShop())
                .subscription(subscription)
                .receiptPositions(Collections.emptyList())
                .build();

        Double currentSpent = budget.getSpent() != null ? budget.getSpent() : 0.0;
        budget.setSpent(currentSpent + transaction.getAmount());

        if (budget.getBudgetTransactions() != null) {
            budget.getBudgetTransactions().add(transaction);
        }

        budgetRepository.save(budget);
    }

    private LocalDate calculateNextPaymentDate(Subscription subscription) {
        LocalDate currentDate = subscription.getPaymentDate();

        return switch (subscription.getPeriod()) {
            case MONTHLY -> currentDate.plusMonths(1);
            case YEARLY -> currentDate.plusYears(1);
            case ONE_TIME -> currentDate;
        };
    }

    private LocalDate convertToLocalDate(Date dateToConvert) {
        return dateToConvert.toInstant()
                .atZone(ZoneId.systemDefault())
                .toLocalDate();
    }
}

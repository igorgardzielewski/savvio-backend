package com.savvio.savvio.service;

import com.savvio.savvio.dto.ShopResponseDTO;
import com.savvio.savvio.dto.SubscriptionAddDTO;
import com.savvio.savvio.dto.SubscriptionResponseDTO;
import com.savvio.savvio.model.*;
import com.savvio.savvio.repository.BudgetRepository;
import com.savvio.savvio.repository.SubscriptionRepostiory;
import com.savvio.savvio.repository.TransactionRepository;
import com.savvio.savvio.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.Date;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionService {
    private final ShopService shopService;
    private final SubscriptionRepostiory subscriptionRepostiory;
    private final UserRepository userRepository;
    private final TransactionRepository transactionRepository;
    private final BudgetRepository budgetRepository;

    @Transactional
    public SubscriptionResponseDTO addSubscription(SavvioUser user, SubscriptionAddDTO dto) {
        SavvioUser managedUser = userRepository.findById(user.getId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        Shop shop = shopService.getShopById(dto.getShopId());

        LocalDate paymentDate = null;
        if (dto.getNextPayment() != null) {
            try {
                if (dto.getNextPayment().contains("T")) {
                    paymentDate = LocalDateTime.parse(dto.getNextPayment(), DateTimeFormatter.ISO_DATE_TIME)
                            .toLocalDate();
                } else {
                    paymentDate = LocalDate.parse(dto.getNextPayment());
                }
            } catch (Exception e) {
                throw new RuntimeException("Invalid date format, expected ISO-8601 or yyyy-MM-dd");
            }
        } else {
            if (dto.getPeriod() != SubscriptionPeriod.ONE_TIME) {
                throw new RuntimeException("Next payment date is required for periodic subscriptions");
            }
        }

        Subscription subscription = Subscription.builder()
                .user(managedUser)
                .shop(shop)
                .paymentDate(paymentDate)
                .price(dto.getPrice())
                .period(dto.getPeriod())
                .shouldNotify(dto.getShouldNotify() != null ? dto.getShouldNotify() : false)
                .color(dto.getColor())
                .build();

        subscriptionRepostiory.save(subscription);

        Budget currentBudget = managedUser.getCurrentBudget();
        if (currentBudget != null && paymentDate != null) {
            LocalDate budgetStart = convertToLocalDate(currentBudget.getDateStart());
            LocalDate budgetEnd = convertToLocalDate(currentBudget.getDateEnd());

            if (!paymentDate.isBefore(budgetStart) && !paymentDate.isAfter(budgetEnd)) {
                Transaction transaction = createTransactionForSubscription(subscription, currentBudget);
                if (subscription.getTransactions() == null) {
                    subscription.setTransactions(new java.util.ArrayList<>());
                }
                subscription.getTransactions().add(transaction);
            }
        }

        return mapToResponseDTO(subscription);
    }

    private Transaction createTransactionForSubscription(Subscription subscription, Budget budget) {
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
        return transaction;
    }

    @Transactional
    public void deleteSubscription(SavvioUser user, Long subscriptionId) {
        Subscription subscription = subscriptionRepostiory.findById(subscriptionId)
                .orElseThrow(() -> new RuntimeException("Subscription not found"));

        if (!subscription.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("You are not allowed to delete this subscription");
        }

        if (subscription.getTransactions() != null) {
            for (Transaction t : subscription.getTransactions()) {
                t.setSubscription(null);
                transactionRepository.save(t);
            }
        }

        subscriptionRepostiory.delete(subscription);
    }

    private LocalDate convertToLocalDate(Date dateToConvert) {
        return dateToConvert.toInstant()
                .atZone(ZoneId.systemDefault())
                .toLocalDate();
    }

    private SubscriptionResponseDTO mapToResponseDTO(Subscription s) {
        ShopResponseDTO shopDto = null;
        if (s.getShop() != null) {
            shopDto = ShopResponseDTO.builder()
                    .id(s.getShop().getId())
                    .name(s.getShop().getName())
                    .logoUrl(s.getShop().getLogoUrl())
                    .categoryId(s.getShop().getCategory() != null ? s.getShop().getCategory().getId() : null)
                    .categoryName(s.getShop().getCategory() != null ? s.getShop().getCategory().getName() : null)
                    .categoryColor(s.getShop().getCategory() != null ? s.getShop().getCategory().getColor() : null)
                    .build();
        }

        final ShopResponseDTO finalShopDto = shopDto;

        java.util.List<com.savvio.savvio.dto.TransactionResponseDTO> transactionDtos = Collections.emptyList();
        if (s.getTransactions() != null && !s.getTransactions().isEmpty()) {
            transactionDtos = s.getTransactions().stream()
                    .map(t -> com.savvio.savvio.dto.TransactionResponseDTO.builder()
                            .id(t.getId())
                            .amount(t.getAmount())
                            .date(t.getTransactionDate())
                            .time(t.getTransactionTime())
                            .shop(finalShopDto)
                            .build())
                    .collect(java.util.stream.Collectors.toList());
        }

        return SubscriptionResponseDTO.builder()
                .id(s.getId())
                .shop(shopDto)
                .color(s.getColor())
                .price(s.getPrice())
                .paymentDate(s.getPaymentDate())
                .period(s.getPeriod())
                .shouldNotify(s.isShouldNotify())
                .transactions(transactionDtos)
                .build();
    }
}

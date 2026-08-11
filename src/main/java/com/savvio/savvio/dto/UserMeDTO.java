package com.savvio.savvio.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserMeDTO {
    private Long id;
    private String email;
    private String firstName;
    private String lastName;
    private String avatarUrl;
    private LocalDate dateOfBirth;
    private boolean active;
    private boolean emailVerified;
    private BudgetResponseDTO currentBudget;
    private List<BudgetSummarySimpleDTO> previousBudgets;
    private List<TransactionResponseDTO> lastTransactions;
    private List<SubscriptionResponseDTO> subscriptions;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private boolean aiTutorialWatched;
    private boolean premium;
    private LocalDateTime premiumUntil;
    private int dailyChatCount;
    private int dailyOcrCount;
    private int dailyChatLimit;
    private int dailyOcrLimit;
    private FamilyResponseDTO family;
    private List<GoalResponseDTO> goals;
}

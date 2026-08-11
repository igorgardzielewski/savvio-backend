package com.savvio.savvio.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportDTO {
    private budgetSummary budgetSummary;

    private java.util.List<categoryBreakdown> categoryBreakdown;

    private java.util.List<topExpenses> topExpenses;

    private java.util.List<dailySpending> dailySpending;

    private SubscriptionsSummary subscriptionsSummary;

    private GoalsSummary goalsSummary;

    private Comparison comparison;

    private String categoryBreakdownAiTip;
    private String dailySpendingAiTip;

    @Data
    public static class budgetSummary {
        private Double budgetLimit;
        private Double totalSpent;
        private Double remaining;
        private Double percentageUsed;
        private String dateStart;
        private String dateEnd;
        private Long transactionCount;
        private String aiTip;
    }

    @Data
    public static class categoryBreakdown {
        private String name;
        private Double allocated;
        private Double spent;
        private Double percentageUsed;
        private String color;
        private String iconUri;
        private Long transactionCount;
    }

    @Data
    public static class topExpenses {
        private Double amount;
        private LocalDate date;
        private LocalTime time;
        private ShopResponseDTO shop;
        private BudgetCategoryShort budgetCategoryShort;
    }

    @Data
    public static class BudgetCategoryShort {
        private String name;
        private String color;
        private String iconUri;
    }

    @Data
    public static class dailySpending {
        private LocalDate date;
        private Double amount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SubscriptionsSummary {
        private Double totalMonthly;
        private Integer count;
        private java.util.List<SubscriptionItem> subscriptions;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SubscriptionItem {
        private String name;
        private Double price;
        private com.savvio.savvio.model.SubscriptionPeriod period;
        private String logoUrl;
        private String color;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GoalsSummary {
        private Integer activeGoals;
        private Double totalDepositsThisMonth;
        private java.util.List<GoalItem> goals;
        private String aiTip;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GoalItem {
        private String name;
        private Double targetAmount;
        private String color;
        private Double currentAmount;
        private Double depositThisMonth;
        private Double percentageComplete;
        private String iconUri;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Comparison {
        private Double previousBudgetSpent;
        private Double spendingChange;
        private Long previousBudgetId;
        private CompareTo compareTo;
    }

    public enum CompareTo {
        PREVIOUS_MONTH,
        ACTUAL_MONTH,
    }

}

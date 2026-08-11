package com.savvio.savvio.service;

import com.savvio.savvio.dto.ReportDTO;
import com.savvio.savvio.dto.ShopResponseDTO;
import com.savvio.savvio.exception.BadRequestException;
import com.savvio.savvio.model.*;
import com.savvio.savvio.repository.BudgetRepository;
import com.savvio.savvio.repository.GoalHistoryRepository;
import com.savvio.savvio.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReportService {
    private final BudgetRepository budgetRepository;
    private final GoalHistoryRepository goalHistoryRepository;
    private final UserRepository userRepository;
    private final GeminiService geminiService;

    @Transactional(readOnly = true)
    public ReportDTO getReport(Long budgetId, SavvioUser user) {
        user = userRepository.findById(user.getId())
                .orElseThrow(() -> new BadRequestException("User not found"));
        Budget budget = budgetRepository.findById(budgetId)
                .orElseThrow(() -> new BadRequestException("Budget not found"));

        if (!budget.getUser().getId().equals(user.getId())) {
            throw new BadRequestException("Budget does not belong to user");
        }

        ReportDTO report = ReportDTO.builder()
                .budgetSummary(buildBudgetSummary(budget))
                .categoryBreakdown(buildCategoryBreakdown(budget))
                .topExpenses(buildTopExpenses(budget))
                .dailySpending(buildDailySpending(budget))
                .subscriptionsSummary(buildSubscriptionsSummary(user, budget))
                .goalsSummary(buildGoalsSummary(user, budget))
                .comparison(buildComparison(user, budget))
                .build();

        fillAiTips(report);

        return report;
    }

    private ReportDTO.budgetSummary buildBudgetSummary(Budget budget) {
        Double limit = budget.getBudgetLimit() != null ? budget.getBudgetLimit() : 0.0;
        Double spent = budget.getSpent() != null ? budget.getSpent() : 0.0;
        Double remaining = limit - spent;
        Double percentageUsed;
        if (limit > 0) {
            percentageUsed = (spent / limit) * 100;
        } else {
            percentageUsed = spent > 0 ? 100.0 : 0.0;
        }

        long transactionCount = budget.getBudgetTransactions() != null
                ? budget.getBudgetTransactions().size()
                : 0;

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");

        ReportDTO.budgetSummary summary = new ReportDTO.budgetSummary();
        summary.setBudgetLimit(limit);
        summary.setTotalSpent(spent);
        summary.setRemaining(remaining);
        summary.setPercentageUsed(Math.round(percentageUsed * 100.0) / 100.0);
        summary.setDateStart(budget.getDateStart() != null ? sdf.format(budget.getDateStart()) : null);
        summary.setDateEnd(budget.getDateEnd() != null ? sdf.format(budget.getDateEnd()) : null);
        summary.setTransactionCount(transactionCount);
        summary.setAiTip(null);

        return summary;
    }

    private List<ReportDTO.categoryBreakdown> buildCategoryBreakdown(Budget budget) {
        if (budget.getBudgetCategories() == null) {
            return Collections.emptyList();
        }

        List<Transaction> transactions = budget.getBudgetTransactions() != null
                ? budget.getBudgetTransactions()
                : Collections.emptyList();

        return budget.getBudgetCategories().stream().map(category -> {
            long txCount = transactions.stream()
                    .filter(t -> t.getBudgetCategory() != null
                            && t.getBudgetCategory().getId().equals(category.getId()))
                    .count();

            Double allocated = category.getAllocated() != null ? category.getAllocated() : 0.0;
            Double spent = category.getSpent() != null ? category.getSpent() : 0.0;
            Double percentageUsed = allocated > 0 ? (spent / allocated) * 100 : 0.0;

            ReportDTO.categoryBreakdown cb = new ReportDTO.categoryBreakdown();
            cb.setName(category.getName());
            cb.setAllocated(allocated);
            cb.setSpent(spent);
            cb.setPercentageUsed(Math.round(percentageUsed * 100.0) / 100.0);
            cb.setColor(category.getColor());
            cb.setIconUri(category.getIconUri());
            cb.setTransactionCount(txCount);
            return cb;
        }).collect(Collectors.toList());
    }

    private List<ReportDTO.topExpenses> buildTopExpenses(Budget budget) {
        if (budget.getBudgetTransactions() == null) {
            return Collections.emptyList();
        }

        return budget.getBudgetTransactions().stream()
                .sorted(Comparator.comparingDouble(Transaction::getAmount).reversed())
                .limit(5)
                .map(t -> {
                    ReportDTO.topExpenses te = new ReportDTO.topExpenses();
                    if (t.getBudgetCategory() != null) {
                        te.setBudgetCategoryShort(new ReportDTO.BudgetCategoryShort());
                        te.getBudgetCategoryShort().setName(t.getBudgetCategory().getName());
                        te.getBudgetCategoryShort().setColor(t.getBudgetCategory().getColor());
                        te.getBudgetCategoryShort().setIconUri(t.getBudgetCategory().getIconUri());
                    } else {
                        te.setBudgetCategoryShort(null);
                    }
                    te.setAmount(t.getAmount());
                    te.setDate(t.getTransactionDate());
                    te.setTime(t.getTransactionTime());
                    te.setShop(mapShop(t.getShop()));
                    return te;
                })
                .collect(Collectors.toList());
    }

    private ShopResponseDTO mapShop(Shop shop) {
        if (shop == null)
            return null;
        return ShopResponseDTO.builder()
                .id(shop.getId())
                .name(shop.getName())
                .logoUrl(shop.getLogoUrl())
                .categoryId(shop.getCategory() != null ? shop.getCategory().getId() : null)
                .categoryName(shop.getCategory() != null ? shop.getCategory().getName() : null)
                .categoryColor(shop.getCategory() != null ? shop.getCategory().getColor() : null)
                .build();
    }

    private List<ReportDTO.dailySpending> buildDailySpending(Budget budget) {
        if (budget.getBudgetTransactions() == null) {
            return Collections.emptyList();
        }
        LocalDate budgetStart = budget.getDateStart() != null
                ? budget.getDateStart().toInstant().atZone(ZoneId.systemDefault()).toLocalDate()
                : null;
        LocalDate budgetEnd = budget.getDateEnd() != null
                ? budget.getDateEnd().toInstant().atZone(ZoneId.systemDefault()).toLocalDate()
                : null;
        Map<LocalDate, Double> dailyMap = budget.getBudgetTransactions().stream()
                .filter(t -> t.getTransactionDate() != null &&
                        !t.getTransactionDate().isBefore(budgetStart)
                        && !t.getTransactionDate().isAfter(budgetEnd))

                .collect(Collectors.groupingBy(
                        Transaction::getTransactionDate,
                        Collectors.summingDouble(Transaction::getAmount)));

        return dailyMap.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> {
                    ReportDTO.dailySpending ds = new ReportDTO.dailySpending();
                    ds.setDate(entry.getKey());
                    ds.setAmount(Math.round(entry.getValue() * 100.0) / 100.0);
                    return ds;
                })
                .collect(Collectors.toList());
    }

    private ReportDTO.SubscriptionsSummary buildSubscriptionsSummary(SavvioUser user, Budget budget) {
        List<Subscription> allSubscriptions = user.getSubscriptions();
        if (allSubscriptions == null || allSubscriptions.isEmpty()) {
            return ReportDTO.SubscriptionsSummary.builder()
                    .totalMonthly(0.0)
                    .count(0)
                    .subscriptions(Collections.emptyList())
                    .build();
        }

        LocalDate budgetStart = budget.getDateStart() != null
                ? budget.getDateStart().toInstant().atZone(ZoneId.systemDefault()).toLocalDate()
                : null;
        LocalDate budgetEnd = budget.getDateEnd() != null
                ? budget.getDateEnd().toInstant().atZone(ZoneId.systemDefault()).toLocalDate()
                : null;

        List<Subscription> subscriptions = allSubscriptions.stream()
                .filter(s -> {
                    if (budgetStart == null || budgetEnd == null)
                        return false;

                    if (s.getPaymentDate() == null)
                        return false;

                    if (s.getPeriod() == SubscriptionPeriod.ONE_TIME) {
                        return !s.getPaymentDate().isBefore(budgetStart)
                                && !s.getPaymentDate().isAfter(budgetEnd);
                    }

                    int paymentDay = s.getPaymentDate().getDayOfMonth();

                    if (s.getPeriod() == SubscriptionPeriod.YEARLY) {
                        int paymentMonth = s.getPaymentDate().getMonthValue();
                        for (int year = budgetStart.getYear(); year <= budgetEnd.getYear(); year++) {
                            try {
                                LocalDate paymentInYear = LocalDate.of(year, paymentMonth,
                                        Math.min(paymentDay, LocalDate.of(year, paymentMonth, 1).lengthOfMonth()));
                                if (!paymentInYear.isBefore(budgetStart) && !paymentInYear.isAfter(budgetEnd)) {
                                    return true;
                                }
                            } catch (Exception ignored) {
                            }
                        }
                        return false;
                    }

                    LocalDate current = budgetStart.withDayOfMonth(1);
                    while (!current.isAfter(budgetEnd)) {
                        int lastDay = current.lengthOfMonth();
                        LocalDate paymentInMonth = current.withDayOfMonth(Math.min(paymentDay, lastDay));
                        if (!paymentInMonth.isBefore(budgetStart) && !paymentInMonth.isAfter(budgetEnd)) {
                            return true;
                        }
                        current = current.plusMonths(1);
                    }
                    return false;
                })
                .collect(Collectors.toList());

        List<ReportDTO.SubscriptionItem> items = subscriptions.stream()
                .map(s -> ReportDTO.SubscriptionItem.builder()
                        .name(s.getShop() != null ? s.getShop().getName() : "Unknown")
                        .price(s.getPrice())
                        .period(s.getPeriod())
                        .logoUrl(s.getShop() != null ? s.getShop().getLogoUrl() : null)
                        .color(s.getColor())
                        .build())
                .collect(Collectors.toList());

        Double total = subscriptions.stream()
                .mapToDouble(s -> s.getPrice() != null ? s.getPrice() : 0.0)
                .sum();

        return ReportDTO.SubscriptionsSummary.builder()
                .totalMonthly(Math.round(total * 100.0) / 100.0)
                .count(subscriptions.size())
                .subscriptions(items)
                .build();
    }

    private ReportDTO.GoalsSummary buildGoalsSummary(SavvioUser user, Budget budget) {
        List<Goal> goals = user.getGoals();
        if (goals == null || goals.isEmpty()) {
            return ReportDTO.GoalsSummary.builder()
                    .activeGoals(0)
                    .totalDepositsThisMonth(0.0)
                    .goals(Collections.emptyList())
                    .aiTip(null)
                    .build();
        }

        LocalDateTime budgetStart = budget.getDateStart() != null
                ? budget.getDateStart().toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime()
                : null;
        LocalDateTime budgetEnd = budget.getDateEnd() != null
                ? budget.getDateEnd().toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime()
                : null;

        double totalDeposits = 0.0;

        List<ReportDTO.GoalItem> goalItems = new ArrayList<>();
        for (Goal goal : goals) {
            double depositThisMonth = 0.0;
            List<GoalHistory> history = goalHistoryRepository.findByGoalIdOrderByCreatedAtDesc(goal.getId());
            if (history != null && budgetStart != null && budgetEnd != null) {
                depositThisMonth = history.stream()
                        .filter(h -> h.getCreatedAt() != null
                                && !h.getCreatedAt().isBefore(budgetStart)
                                && !h.getCreatedAt().isAfter(budgetEnd))
                        .mapToDouble(h -> h.getAmount() != null ? h.getAmount() : 0.0)
                        .sum();
            }
            totalDeposits += depositThisMonth;

            Double target = goal.getAmount() != null ? goal.getAmount() : 0.0;
            Double current = goal.getCurrentAmount() != null ? goal.getCurrentAmount() : 0.0;
            Double percentageComplete = target > 0 ? (current / target) * 100 : 0.0;

            goalItems.add(ReportDTO.GoalItem.builder()
                    .name(goal.getName())
                    .iconUri(goal.getIcon_sf_symbol())
                    .color(goal.getColor())
                    .targetAmount(target)
                    .currentAmount(current)
                    .depositThisMonth(Math.round(depositThisMonth * 100.0) / 100.0)
                    .percentageComplete(Math.round(percentageComplete * 100.0) / 100.0)
                    .build());
        }

        return ReportDTO.GoalsSummary.builder()
                .activeGoals(goals.size())
                .totalDepositsThisMonth(Math.round(totalDeposits * 100.0) / 100.0)
                .goals(goalItems)
                .aiTip(null)
                .build();
    }

    private ReportDTO.Comparison buildComparison(SavvioUser user, Budget selectedBudget) {
        Budget currentBudget = user.getCurrentBudget();
        if (currentBudget == null) {
            return null;
        }

        boolean isCurrentBudget = currentBudget.getId().equals(selectedBudget.getId());

        if (isCurrentBudget) {
            Budget previousBudget = findPreviousBudget(user, currentBudget);
            if (previousBudget == null) {
                return null;
            }

            Double currentSpent = selectedBudget.getSpent() != null ? selectedBudget.getSpent() : 0.0;
            Double previousSpent = previousBudget.getSpent() != null ? previousBudget.getSpent() : 0.0;

            return ReportDTO.Comparison.builder()
                    .previousBudgetSpent(previousSpent)
                    .spendingChange(Math.round((currentSpent - previousSpent) * 100.0) / 100.0)
                    .previousBudgetId(previousBudget.getId())
                    .compareTo(ReportDTO.CompareTo.PREVIOUS_MONTH)
                    .build();
        } else {
            Double selectedSpent = selectedBudget.getSpent() != null ? selectedBudget.getSpent() : 0.0;
            Double currentSpent = currentBudget.getSpent() != null ? currentBudget.getSpent() : 0.0;

            return ReportDTO.Comparison.builder()
                    .previousBudgetSpent(currentSpent)
                    .spendingChange(Math.round((selectedSpent - currentSpent) * 100.0) / 100.0)
                    .previousBudgetId(currentBudget.getId())
                    .compareTo(ReportDTO.CompareTo.ACTUAL_MONTH)
                    .build();
        }
    }

    private Budget findPreviousBudget(SavvioUser user, Budget currentBudget) {
        List<Budget> allBudgets = budgetRepository.findAllByUserIdOrderByDateStartDesc(user.getId());
        boolean foundCurrent = false;
        for (Budget b : allBudgets) {
            if (foundCurrent) {
                return b;
            }
            if (b.getId().equals(currentBudget.getId())) {
                foundCurrent = true;
            }
        }
        return null;
    }

    private void fillAiTips(ReportDTO report) {
        try {
            String dataSummary = buildReportDataSummary(report);
            List<String> tips = geminiService.generateReportTips(dataSummary);

            if (tips.size() >= 4) {
                if (report.getBudgetSummary() != null) {
                    report.getBudgetSummary().setAiTip(tips.get(0));
                }
                report.setCategoryBreakdownAiTip(tips.get(1));
                report.setDailySpendingAiTip(tips.get(2));
                if (report.getGoalsSummary() != null) {
                    report.getGoalsSummary().setAiTip(tips.get(3));
                }
            }
        } catch (Exception e) {
            log.warn("Failed to fill AI tips for report: {}", e.getMessage());
        }
    }

    private String buildReportDataSummary(ReportDTO report) {
        StringBuilder sb = new StringBuilder();

        if (report.getBudgetSummary() != null) {
            var bs = report.getBudgetSummary();
            sb.append("=== BUDGET SUMMARY ===\n");
            sb.append("Limit: ").append(bs.getBudgetLimit()).append(" zł\n");
            sb.append("Spent: ").append(bs.getTotalSpent()).append(" zł\n");
            sb.append("Remaining: ").append(bs.getRemaining()).append(" zł\n");
            sb.append("Used: ").append(bs.getPercentageUsed()).append("%\n");
            sb.append("Period: ").append(bs.getDateStart()).append(" - ").append(bs.getDateEnd()).append("\n");
            sb.append("Transactions: ").append(bs.getTransactionCount()).append("\n\n");
        }

        if (report.getCategoryBreakdown() != null && !report.getCategoryBreakdown().isEmpty()) {
            sb.append("=== CATEGORY BREAKDOWN ===\n");
            for (var cat : report.getCategoryBreakdown()) {
                sb.append("- ").append(cat.getName())
                        .append(": spent ").append(cat.getSpent())
                        .append(" / ").append(cat.getAllocated()).append(" zł")
                        .append(" (").append(cat.getPercentageUsed()).append("%)")
                        .append(", ").append(cat.getTransactionCount()).append(" transactions\n");
            }
            sb.append("\n");
        }

        if (report.getDailySpending() != null && !report.getDailySpending().isEmpty()) {
            sb.append("=== DAILY SPENDING ===\n");
            for (var ds : report.getDailySpending()) {
                sb.append("- ").append(ds.getDate()).append(": ").append(ds.getAmount()).append(" zł\n");
            }
            sb.append("\n");
        }

        if (report.getGoalsSummary() != null) {
            var gs = report.getGoalsSummary();
            sb.append("=== GOALS ===\n");
            sb.append("Active goals: ").append(gs.getActiveGoals()).append("\n");
            sb.append("Total deposits this period: ").append(gs.getTotalDepositsThisMonth()).append(" zł\n");
            if (gs.getGoals() != null) {
                for (var g : gs.getGoals()) {
                    sb.append("- ").append(g.getName())
                            .append(": ").append(g.getCurrentAmount()).append(" / ").append(g.getTargetAmount())
                            .append(" zł (").append(g.getPercentageComplete()).append("%)")
                            .append(", deposit this period: ").append(g.getDepositThisMonth()).append(" zł\n");
                }
            }
        }

        return sb.toString();
    }
}

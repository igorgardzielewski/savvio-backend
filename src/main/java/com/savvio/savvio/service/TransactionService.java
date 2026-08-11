package com.savvio.savvio.service;

import com.savvio.savvio.dto.*;
import com.savvio.savvio.model.*;
import com.savvio.savvio.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class TransactionService {
    private final TransactionRepository transactionRepository;
    private final BudgetCategoryRepository budgetCategoryRepository;
    private final UserRepository userRepository;
    private final ShopRepository shopRepository;
    private final BudgetRepository budgetRepository;
    private final FamilyNotificationService familyNotificationService;

    @Transactional
    public TransactionResponseDTO createTransaction(SavvioUser user, CreateTransactionDTO dto) {
        SavvioUser managedUser = userRepository.findWithBudgetsById(user.getId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        Budget currentBudget = managedUser.getCurrentBudget();
        if (currentBudget == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "User has no active budget");
        }

        Transaction newUserTransaction = new Transaction();

        try {
            if (dto.getDate().contains("T")) {
                newUserTransaction.setTransactionDate(
                        LocalDateTime.parse(dto.getDate(), DateTimeFormatter.ISO_DATE_TIME).toLocalDate());
            } else {
                newUserTransaction.setTransactionDate(LocalDate.parse(dto.getDate()));
            }
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Invalid date format. Expected ISO-8601 or yyyy-MM-dd");
        }

        if (!isDateInBudget(currentBudget, newUserTransaction.getTransactionDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Transaction date is outside the current budget period");
        }

        if (dto.getTime() != null) {
            newUserTransaction.setTransactionTime(LocalTime.of(dto.getTime().getHours(), dto.getTime().getMinutes()));
        } else {
            newUserTransaction.setTransactionTime(LocalTime.now());
        }

        if (dto.getShopId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Shop ID is required");
        }
        Shop shop = shopRepository.findById(dto.getShopId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Shop not found"));
        newUserTransaction.setShop(shop);

        if (dto.getReceiptPositions() != null && !dto.getReceiptPositions().isEmpty()) {
            List<ReceiptPosition> positions = dto.getReceiptPositions().stream()
                    .map(posDto -> ReceiptPosition.builder()
                            .name(posDto.getName())
                            .quantity(posDto.getQuantity())
                            .unit(mapUnit(posDto.getUnit()))
                            .totalItemPrice(posDto.getTotalItemPrice())
                            .transaction(newUserTransaction)
                            .build())
                    .collect(Collectors.toList());

            newUserTransaction.setReceiptPositions(positions);

            double totalAmount = dto.getReceiptPositions().stream()
                    .mapToDouble(pos -> pos.getQuantity() * pos.getTotalItemPrice())
                    .sum();
            newUserTransaction.setAmount(totalAmount);
        } else {
            if (dto.getAmount() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Amount is required if no receipt positions provided");
            }
            newUserTransaction.setAmount(dto.getAmount());
            newUserTransaction.setReceiptPositions(new ArrayList<>());
        }

        if (dto.getBudgetCategoryId() != null) {
            BudgetCategory budgetCategory = budgetCategoryRepository.findById(dto.getBudgetCategoryId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Budget category not found"));

            newUserTransaction.setBudgetCategory(budgetCategory);

            Double currentCategorySpent = budgetCategory.getSpent() != null ? budgetCategory.getSpent() : 0.0;
            budgetCategory.setSpent(currentCategorySpent + newUserTransaction.getAmount());
        }

        if (currentBudget.getBudgetTransactions() == null) {
            currentBudget.setBudgetTransactions(new ArrayList<>());
        }
        currentBudget.getBudgetTransactions().add(newUserTransaction);

        Double currentBudgetSpent = currentBudget.getSpent() != null ? currentBudget.getSpent() : 0.0;
        currentBudget.setSpent(currentBudgetSpent + newUserTransaction.getAmount());

        budgetRepository.save(currentBudget);

        familyNotificationService.notifyUserFamilyUpdate(user.getId());

        return mapTransactionToDTO(newUserTransaction, currentBudget);
    }

    private Unit mapUnit(String unitStr) {
        if (unitStr == null)
            return Unit.PIECES;
        String normalized = unitStr.trim().toUpperCase();

        return switch (normalized) {
            case "PCS", "SZT", "PIECES" -> Unit.PIECES;
            case "KG", "KILO" -> Unit.KG;
            case "G", "GRAM" -> Unit.G;
            case "L", "LITR" -> Unit.L;
            case "ML" -> Unit.ML;
            default -> Unit.PIECES;
        };
    }

    private boolean isDateInBudget(Budget budget, LocalDate date) {
        if (budget == null || budget.getDateStart() == null || budget.getDateEnd() == null) {
            return false;
        }
        LocalDate start = budget.getDateStart().toInstant()
                .atZone(java.time.ZoneId.systemDefault())
                .toLocalDate();
        LocalDate end = budget.getDateEnd().toInstant()
                .atZone(java.time.ZoneId.systemDefault())
                .toLocalDate();
        return !date.isBefore(start) && !date.isAfter(end);
    }

    @Transactional(readOnly = true)
    public Map<String, List<TransactionResponseDTO>> getAllTransactions(SavvioUser user) {
        List<Transaction> transactions = transactionRepository.findAllByUserIdOrderByDateDesc(user.getId());

        List<Budget> userBudgets = budgetRepository.findAll().stream()
                .filter(b -> b.getUser() != null && b.getUser().getId().equals(user.getId()))
                .toList();

        List<TransactionResponseDTO> dtos = transactions.stream()
                .map(t -> {
                    Budget transactionBudget = userBudgets.stream()
                            .filter(b -> b.getBudgetTransactions() != null && b.getBudgetTransactions().contains(t))
                            .findFirst()
                            .orElse(null);
                    return mapTransactionToDTO(t, transactionBudget);
                })
                .collect(Collectors.toList());

        return dtos.stream()
                .collect(Collectors.groupingBy(
                        t -> t.getDate().toString(),
                        LinkedHashMap::new,
                        Collectors.toList()));
    }

    @Transactional(readOnly = true)
    public Map<String, List<TransactionResponseDTO>> getTransactionsForBudget(Long budgetId) {
        Budget budget = budgetRepository.findById(budgetId)
                .orElseThrow(() -> new RuntimeException("Budget not found"));

        List<Transaction> transactions = transactionRepository.findAllByBudgetIdOrderByDateDesc(budgetId);

        List<TransactionResponseDTO> dtos = transactions.stream()
                .map(t -> mapTransactionToDTO(t, budget))
                .collect(Collectors.toList());

        return dtos.stream()
                .collect(Collectors.groupingBy(
                        t -> t.getDate().toString(),
                        LinkedHashMap::new,
                        Collectors.toList()));
    }

    private TransactionResponseDTO mapTransactionToDTO(Transaction t, Budget currentBudget) {
        ShopResponseDTO shopDto = null;
        if (t.getShop() != null) {
            shopDto = ShopResponseDTO.builder()
                    .id(t.getShop().getId())
                    .name(t.getShop().getName())
                    .logoUrl(t.getShop().getLogoUrl())
                    .categoryId(t.getShop().getCategory() != null ? t.getShop().getCategory().getId() : null)
                    .categoryName(t.getShop().getCategory() != null ? t.getShop().getCategory().getName() : null)
                    .categoryColor(t.getShop().getCategory() != null ? t.getShop().getCategory().getColor() : null)
                    .build();
        }

        BudgetSummaryDTO budgetDto = null;
        if (currentBudget != null) {
            budgetDto = BudgetSummaryDTO.builder()
                    .id(currentBudget.getId())
                    .budgetLimit(currentBudget.getBudgetLimit())
                    .spent(currentBudget.getSpent())
                    .build();
        }

        List<ReceiptPositionResponseDTO> receiptDtos = null;
        if (t.getReceiptPositions() != null) {
            receiptDtos = t.getReceiptPositions().stream()
                    .map(r -> ReceiptPositionResponseDTO.builder()
                            .id(r.getId())
                            .name(r.getName())
                            .quantity(r.getQuantity())
                            .unit(r.getUnit() != null ? r.getUnit().name() : null)
                            .totalItemPrice(r.getTotalItemPrice())
                            .build())
                    .collect(Collectors.toList());
        }
        BudgetCategoryDTO budgetCategoryDto = null;
        if (t.getBudgetCategory() != null) {
            budgetCategoryDto = BudgetCategoryDTO.builder()
                    .id(t.getBudgetCategory().getId())
                    .name(t.getBudgetCategory().getName())
                    .iconUri(t.getBudgetCategory().getIconUri())
                    .color(t.getBudgetCategory().getColor())
                    .allocated(t.getBudgetCategory().getAllocated())
                    .spent(t.getBudgetCategory().getSpent())
                    .build();
        }
        return TransactionResponseDTO.builder()
                .id(t.getId())
                .amount(t.getAmount() != null ? t.getAmount() : 0.0)
                .date(t.getTransactionDate())
                .time(t.getTransactionTime())
                .type(t.getType())
                .shop(shopDto)
                .budget(budgetDto)
                .budgetCategory(budgetCategoryDto)
                .receiptPositions(receiptDtos)
                .build();
    }

    @Transactional
    public void deleteTransaction(SavvioUser user, Long transactionId) {
        Transaction transaction = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found"));

        Budget transactionBudget = budgetRepository.findAll().stream()
                .filter(b -> b.getBudgetTransactions() != null && b.getBudgetTransactions().contains(transaction))
                .findFirst()
                .orElse(null);

        if (transactionBudget != null) {
            Double currentBudgetSpent = transactionBudget.getSpent() != null ? transactionBudget.getSpent() : 0.0;
            transactionBudget.setSpent(Math.max(0, currentBudgetSpent - transaction.getAmount()));
            transactionBudget.getBudgetTransactions().remove(transaction);
            budgetRepository.save(transactionBudget);
        }

        if (transaction.getBudgetCategory() != null) {
            BudgetCategory category = transaction.getBudgetCategory();
            Double currentCategorySpent = category.getSpent() != null ? category.getSpent() : 0.0;
            category.setSpent(Math.max(0, currentCategorySpent - transaction.getAmount()));
            budgetCategoryRepository.save(category);
        }

        transactionRepository.delete(transaction);

        familyNotificationService.notifyUserFamilyUpdate(user.getId());
    }

    @Transactional
    public TransactionResponseDTO updateTransaction(SavvioUser user, Long transactionId, UpdateTransactionDTO dto) {
        Transaction transaction = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found"));

        double oldAmount = transaction.getAmount() != null ? transaction.getAmount() : 0.0;
        BudgetCategory oldCategory = transaction.getBudgetCategory();

        Budget transactionBudget = budgetRepository.findAll().stream()
                .filter(b -> b.getBudgetTransactions() != null && b.getBudgetTransactions().contains(transaction))
                .findFirst()
                .orElse(null);

        if (dto.getDate() != null) {
            try {
                if (dto.getDate().contains("T")) {
                    transaction.setTransactionDate(
                            LocalDateTime.parse(dto.getDate(), DateTimeFormatter.ISO_DATE_TIME).toLocalDate());
                } else {
                    transaction.setTransactionDate(LocalDate.parse(dto.getDate()));
                }
            } catch (Exception e) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Invalid date format. Expected ISO-8601 or yyyy-MM-dd");
            }
        }

        if (dto.getTime() != null) {
            transaction.setTransactionTime(LocalTime.of(dto.getTime().getHours(), dto.getTime().getMinutes()));
        }

        if (dto.getShopId() != null) {
            Shop shop = shopRepository.findById(dto.getShopId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Shop not found"));
            transaction.setShop(shop);
        }

        if (dto.getReceiptPositions() != null) {
            transaction.getReceiptPositions().clear();

            if (!dto.getReceiptPositions().isEmpty()) {
                List<ReceiptPosition> positions = dto.getReceiptPositions().stream()
                        .map(posDto -> ReceiptPosition.builder()
                                .name(posDto.getName())
                                .quantity(posDto.getQuantity())
                                .unit(mapUnit(posDto.getUnit()))
                                .totalItemPrice(posDto.getTotalItemPrice())
                                .transaction(transaction)
                                .build())
                        .collect(Collectors.toList());

                transaction.getReceiptPositions().addAll(positions);

                double totalAmount = dto.getReceiptPositions().stream()
                        .mapToDouble(pos -> pos.getQuantity() * pos.getTotalItemPrice())
                        .sum();
                transaction.setAmount(totalAmount);
            } else {
                if (dto.getAmount() != null) {
                    transaction.setAmount(dto.getAmount());
                } else {
                    transaction.setAmount(0.0);
                }
            }
        } else if (dto.getAmount() != null) {
            transaction.setAmount(dto.getAmount());
        }

        double newAmount = transaction.getAmount() != null ? transaction.getAmount() : 0.0;

        if (dto.getBudgetCategoryId() != null) {
            BudgetCategory newCategory = budgetCategoryRepository.findById(dto.getBudgetCategoryId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Budget category not found"));

            if (oldCategory != null && !oldCategory.equals(newCategory)) {

                Double oldCategorySpent = oldCategory.getSpent() != null ? oldCategory.getSpent() : 0.0;
                oldCategory.setSpent(Math.max(0, oldCategorySpent - oldAmount));
                budgetCategoryRepository.save(oldCategory);

                Double newCategorySpent = newCategory.getSpent() != null ? newCategory.getSpent() : 0.0;
                newCategory.setSpent(newCategorySpent + newAmount);
                budgetCategoryRepository.save(newCategory);
            } else if (oldCategory != null && oldCategory.equals(newCategory)) {

                Double categorySpent = newCategory.getSpent() != null ? newCategory.getSpent() : 0.0;
                newCategory.setSpent(Math.max(0, categorySpent - oldAmount + newAmount));
                budgetCategoryRepository.save(newCategory);
            } else {

                Double newCategorySpent = newCategory.getSpent() != null ? newCategory.getSpent() : 0.0;
                newCategory.setSpent(newCategorySpent + newAmount);
                budgetCategoryRepository.save(newCategory);
            }

            transaction.setBudgetCategory(newCategory);
        } else {
            if (oldCategory != null) {
                Double oldCategorySpent = oldCategory.getSpent() != null ? oldCategory.getSpent() : 0.0;
                oldCategory.setSpent(Math.max(0, oldCategorySpent - oldAmount));
                budgetCategoryRepository.save(oldCategory);
                transaction.setBudgetCategory(null);
            }
        }

        if (transactionBudget != null) {
            Double currentBudgetSpent = transactionBudget.getSpent() != null ? transactionBudget.getSpent() : 0.0;
            transactionBudget.setSpent(Math.max(0, currentBudgetSpent - oldAmount + newAmount));
            budgetRepository.save(transactionBudget);
        }

        transactionRepository.save(transaction);

        familyNotificationService.notifyUserFamilyUpdate(user.getId());

        return mapTransactionToDTO(transaction, transactionBudget);
    }
}
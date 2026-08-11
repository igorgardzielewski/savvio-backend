package com.savvio.savvio.service;

import com.savvio.savvio.dto.*;
import com.savvio.savvio.model.Budget;
import com.savvio.savvio.model.BudgetCategory;
import com.savvio.savvio.model.SavvioUser;
import com.savvio.savvio.model.Transaction;
import com.savvio.savvio.repository.BudgetCategoryRepository;
import com.savvio.savvio.repository.BudgetRepository;
import com.savvio.savvio.repository.TransactionRepository;
import com.savvio.savvio.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BudgetUserService {

    private final UserRepository userRepository;
    private final BudgetRepository budgetRepository;
    private final TransactionService transactionService;
    private final TransactionRepository transactionRepository;
    private final BudgetCategoryRepository budgetCategoryRepository;
    private final FamilyNotificationService familyNotificationService;

    @Transactional(readOnly = true)
    public List<BudgetCategoryWithLimitDTO> getCurrentUserBudgetCategories(SavvioUser user) {
        SavvioUser managedUser = userRepository.findWithBudgetsById(user.getId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        Budget currentBudget = managedUser.getCurrentBudget();
        if (currentBudget == null) {
            return List.of();
        }

        List<BudgetCategory> categories = currentBudget.getBudgetCategories();
        if (categories == null || categories.isEmpty()) {
            return List.of();
        }

        Budget finalCurrentBudget = currentBudget;
        return categories.stream()
                .map(category -> convertCategoryToWithLimitDTO(category, finalCurrentBudget))
                .collect(Collectors.toList());
    }

    @Transactional
    public BudgetCategoryWithLimitDTO addCategoryToCurrentBudget(SavvioUser user, BudgetCategoryAddDTO categoryDTO) {
        SavvioUser managedUser = userRepository.findWithBudgetsById(user.getId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        Budget currentBudget = managedUser.getCurrentBudget();
        if (currentBudget == null) {
            currentBudget = new Budget();
            currentBudget.setSpent((double) 0);
            currentBudget.setBudgetLimit((double) 0L);
            currentBudget.setBudgetCategories(new ArrayList<>());
            currentBudget.setUser(managedUser);
            Budget savedBudget = budgetRepository.save(currentBudget);
            managedUser.setCurrentBudget(savedBudget);
            userRepository.save(managedUser);
            currentBudget = savedBudget;
        }

        BudgetCategory category = BudgetCategory.builder()
                .name(categoryDTO.getName())
                .iconUri(categoryDTO.getIconUri())
                .color(categoryDTO.getColor())
                .allocated(categoryDTO.getAllocated())
                .spent((double) 0L)
                .build();

        List<BudgetCategory> categories = currentBudget.getBudgetCategories();
        if (categories == null) {
            categories = new ArrayList<>();
            currentBudget.setBudgetCategories(categories);
        }
        categories.add(category);

        Double currentLimit = currentBudget.getBudgetLimit() != null ? currentBudget.getBudgetLimit() : 0L;
        Double categoryAllocated = category.getAllocated() != null ? category.getAllocated() : 0L;
        currentBudget.setBudgetLimit(currentLimit + categoryAllocated);

        Budget savedBudget = budgetRepository.save(currentBudget);

        BudgetCategory savedCategory = savedBudget.getBudgetCategories()
                .get(savedBudget.getBudgetCategories().size() - 1);

        familyNotificationService.notifyUserFamilyUpdate(user.getId());

        return convertCategoryToWithLimitDTO(savedCategory, savedBudget);
    }

    @Transactional
    public BudgetResponseDTO createBudgetForUser(SavvioUser user, boolean takeOldBudget, boolean useAI, Date dateEnd) {
        SavvioUser managedUser = userRepository.findWithBudgetsById(user.getId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        Budget oldBudget = managedUser.getCurrentBudget();
        Budget newBudget = new Budget();

        newBudget.setDateStart(new Date());
        newBudget.setDateEnd(dateEnd);

        newBudget.setSpent((double) 0L);
        newBudget.setBudgetLimit((double) 0L);

        if (takeOldBudget && oldBudget != null) {
            if (oldBudget.getBudgetCategories() != null && !oldBudget.getBudgetCategories().isEmpty()) {
                List<BudgetCategory> copiedCategories = new ArrayList<>();
                Double totalAllocated = (double) 0L;

                for (BudgetCategory oldCategory : oldBudget.getBudgetCategories()) {
                    BudgetCategory newCategory = BudgetCategory.builder()
                            .name(oldCategory.getName())
                            .iconUri(oldCategory.getIconUri())
                            .color(oldCategory.getColor())
                            .allocated(oldCategory.getAllocated())
                            .spent((double) 0L)
                            .build();
                    copiedCategories.add(newCategory);

                    totalAllocated += (oldCategory.getAllocated() != null ? oldCategory.getAllocated() : 0L);
                }

                newBudget.setBudgetCategories(copiedCategories);
                newBudget.setBudgetLimit((double) totalAllocated);
            } else {
                newBudget.setBudgetCategories(new ArrayList<>());
                newBudget.setBudgetLimit((double) 0L);
            }
        } else {
            newBudget.setBudgetCategories(new ArrayList<>());
            newBudget.setBudgetLimit((double) 0L);
        }

        if (useAI) {
        }

        newBudget.setUser(managedUser);

        Budget savedBudget = budgetRepository.save(newBudget);

        if (oldBudget != null) {
            if (oldBudget.getUser() == null) {
                oldBudget.setUser(managedUser);
                budgetRepository.save(oldBudget);
            }

            List<Budget> allBudgets = managedUser.getAllBudgets();
            if (allBudgets == null) {
                allBudgets = new ArrayList<>();
                managedUser.setAllBudgets(allBudgets);
            }
            allBudgets.size();
            if (!allBudgets.contains(oldBudget)) {
                allBudgets.add(oldBudget);
            }
        }

        managedUser.setCurrentBudget(savedBudget);
        userRepository.save(managedUser);

        familyNotificationService.notifyUserFamilyUpdate(user.getId());

        return convertToDTO(savedBudget);
    }

    @Transactional(readOnly = true)
    public BudgetResponseDTO convertToDTO(Budget budget) {
        if (budget == null) {
            return null;
        }

        List<BudgetCategoryDTO> categoryDTOs = null;
        if (budget.getBudgetCategories() != null) {
            Budget finalBudget = budget;
            categoryDTOs = budget.getBudgetCategories().stream()
                    .map(category -> convertCategoryToDTO(category, finalBudget))
                    .collect(Collectors.toList());
        }

        return BudgetResponseDTO.builder()
                .id(budget.getId())
                .budgetLimit(budget.getBudgetLimit())
                .spent(budget.getSpent())
                .dateStart(budget.getDateStart())
                .dateEnd(budget.getDateEnd())
                .createdAt(budget.getCreatedAt())
                .updatedAt(budget.getUpdatedAt())
                .budgetCategories(categoryDTOs)
                .build();
    }

    public BudgetCategoryDTO convertCategoryToDTO(BudgetCategory category, Budget budget) {
        return BudgetCategoryDTO.builder()
                .id(category.getId())
                .name(category.getName())
                .iconUri(category.getIconUri())
                .color(category.getColor())
                .allocated(category.getAllocated())
                .spent(category.getSpent())
                .createdAt(category.getCreatedAt())
                .updatedAt(category.getUpdatedAt())
                .build();
    }

    public BudgetCategoryDTO convertCategoryToDTO(BudgetCategory category) {
        return convertCategoryToDTO(category, null);
    }

    public BudgetCategoryWithLimitDTO convertCategoryToWithLimitDTO(BudgetCategory category, Budget budget) {
        BudgetCategoryDTO categoryDTO = convertCategoryToDTO(category, budget);

        return BudgetCategoryWithLimitDTO.builder()
                .budgetLimit(budget != null ? budget.getBudgetLimit() : null)
                .budgetCategory(categoryDTO)
                .build();
    }

    @Transactional(readOnly = true)
    public BudgetWithTransactionsDTO getBudgetWithTransactions(SavvioUser user, Long budgetId) {

        Budget budget = budgetRepository.findById(budgetId)
                .orElseThrow(() -> new RuntimeException("Budget not found"));

        if (!budget.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("Budget does not belong to user");
        }

        List<BudgetCategoryDTO> categoryDTOs = null;
        if (budget.getBudgetCategories() != null) {
            categoryDTOs = budget.getBudgetCategories().stream()
                    .map(category -> convertCategoryToDTO(category, budget))
                    .collect(Collectors.toList());
        }

        var transactions = transactionService.getTransactionsForBudget(budgetId);

        return BudgetWithTransactionsDTO.builder()
                .id(budget.getId())
                .budgetLimit(budget.getBudgetLimit())
                .spent(budget.getSpent())
                .dateStart(budget.getDateStart())
                .dateEnd(budget.getDateEnd())
                .budgetCategories(categoryDTOs)
                .transactions(transactions)
                .build();
    }

    @Transactional
    public BudgetUpdateDTO updateBudget(SavvioUser user, BudgetUpdateDTO dto) {
        if (dto == null || dto.getDateEnd() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "dateEnd is required");
        }

        SavvioUser managedUser = userRepository.findWithBudgetsById(user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Budget currentBudget = managedUser.getCurrentBudget();
        if (currentBudget == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You have no budgets yet");
        }
        if (currentBudget.getDateStart() != null && dto.getDateEnd().before(currentBudget.getDateStart())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "dateEnd cannot be before dateStart");
        }
        currentBudget.setDateEnd(dto.getDateEnd());
        Budget saved = budgetRepository.save(currentBudget);

        familyNotificationService.notifyUserFamilyUpdate(user.getId());

        return BudgetUpdateDTO.builder()
                .dateEnd(saved.getDateEnd())
                .build();
    }

    @Transactional
    public BudgetWithTransactionsDTO deleteBudgetCategory(SavvioUser user, Long categoryId) {
        SavvioUser managedUser = userRepository.findWithBudgetsById(user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        Budget budget = managedUser.getCurrentBudget();
        if (budget == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You have no budgets yet");
        }

        BudgetCategory categoryToDelete = budget.getBudgetCategories().stream()
                .filter(category -> category.getId().equals(categoryId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Budget category not found"));

        List<Transaction> transactions = transactionRepository.findAllByBudgetCategoryId(categoryId);
        for (Transaction transaction : transactions) {
            transaction.setBudgetCategory(null);
            transactionRepository.save(transaction);
        }

        Double categoryAllocated = categoryToDelete.getAllocated() != null ? categoryToDelete.getAllocated() : 0.0;
        Double currentBudgetLimit = budget.getBudgetLimit() != null ? budget.getBudgetLimit() : 0.0;

        budget.setBudgetLimit(Math.max(0, currentBudgetLimit - categoryAllocated));

        budget.getBudgetCategories().remove(categoryToDelete);

        budgetRepository.save(budget);

        familyNotificationService.notifyUserFamilyUpdate(user.getId());

        return BudgetWithTransactionsDTO.builder()
                .id(budget.getId())
                .budgetLimit(budget.getBudgetLimit())
                .spent(budget.getSpent())
                .dateStart(budget.getDateStart())
                .dateEnd(budget.getDateEnd())
                .budgetCategories(budget.getBudgetCategories().stream()
                        .map(category -> convertCategoryToDTO(category, budget))
                        .collect(Collectors.toList()))
                .transactions(transactionService.getTransactionsForBudget(budget.getId()))
                .build();
    }

    @Transactional
    public BudgetCategoryDTO updateBudgetCategory(SavvioUser user, BudgetCategoryDTO dto) {
        if (dto == null || dto.getId() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "id is required");
        SavvioUser managedUser = userRepository.findWithBudgetsById(user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Budget budget = managedUser.getCurrentBudget();
        if (budget == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You have no budgets yet");
        }

        if (budget.getBudgetCategories() == null || budget.getBudgetCategories().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Budget has no categories");
        }

        BudgetCategory categoryToUpdate = budget.getBudgetCategories().stream()
                .filter(category -> category.getId().equals(dto.getId()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Budget category not found"));

        if (dto.getName() != null)
            categoryToUpdate.setName(dto.getName());
        if (dto.getIconUri() != null)
            categoryToUpdate.setIconUri(dto.getIconUri());
        if (dto.getColor() != null)
            categoryToUpdate.setColor(dto.getColor());
        if (dto.getAllocated() != null) {
            double oldBudgetLimit = budget.getBudgetLimit() != null ? budget.getBudgetLimit() : 0.0;
            double oldAllocated = categoryToUpdate.getAllocated() != null ? categoryToUpdate.getAllocated() : 0.0;
            double diff = dto.getAllocated() - oldAllocated;
            budget.setBudgetLimit(Math.max(0, oldBudgetLimit + diff));
            categoryToUpdate.setAllocated(dto.getAllocated());
            budgetRepository.save(budget);
        }
        budgetCategoryRepository.save(categoryToUpdate);

        familyNotificationService.notifyUserFamilyUpdate(user.getId());

        return convertCategoryToDTO(categoryToUpdate);
    }
}

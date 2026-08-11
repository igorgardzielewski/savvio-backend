package com.savvio.savvio.controller;

import com.savvio.savvio.dto.*;
import com.savvio.savvio.model.SavvioUser;
import com.savvio.savvio.service.BudgetUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/budgetUser")
@RequiredArgsConstructor
public class UserBudgetController {
    private final BudgetUserService budgetUserService;

    @GetMapping("/categories")
    public ResponseEntity<List<BudgetCategoryWithLimitDTO>> getAllCurrentUserBudgetCategories(@AuthenticationPrincipal SavvioUser user) {
        return ResponseEntity.ok(budgetUserService.getCurrentUserBudgetCategories(user));
    }

    @PostMapping("/category/add")
    public ResponseEntity<BudgetCategoryWithLimitDTO> addCategoryToCurrentBudget(@AuthenticationPrincipal SavvioUser user,
                                                                                  @RequestBody BudgetCategoryAddDTO category) {
        return ResponseEntity.ok(budgetUserService.addCategoryToCurrentBudget(user, category));
    }

    @PostMapping("/create")
    public ResponseEntity<BudgetResponseDTO> createNewBudget(@AuthenticationPrincipal SavvioUser user,
                                                              @RequestBody CreateBudgetDTO dto) {
        BudgetResponseDTO responseDTO = budgetUserService.createBudgetForUser(
                user,
                dto.isTakeOldBudget(),
                dto.isUseAI(),
                dto.getDateEnd()
        );
        return ResponseEntity.ok(responseDTO);
    }

    @GetMapping("/{budgetId}")
    public ResponseEntity<BudgetWithTransactionsDTO> getBudgetWithTransactions(
            @AuthenticationPrincipal SavvioUser user,
            @PathVariable Long budgetId) {
        return ResponseEntity.ok(budgetUserService.getBudgetWithTransactions(user, budgetId));
    }
    @PutMapping("/edit/budget")
    public ResponseEntity<BudgetUpdateDTO> editBudget(
            @AuthenticationPrincipal SavvioUser user,
            @RequestBody BudgetUpdateDTO dto
    )
    {
        return ResponseEntity.ok(budgetUserService.updateBudget( user, dto));
    }
    @DeleteMapping("/budgetCategory/{budgetCategoryId}")
    public ResponseEntity<BudgetWithTransactionsDTO> deleteBudgetCategory(
            @PathVariable Long budgetCategoryId,
            @AuthenticationPrincipal SavvioUser user
    ) {

        return ResponseEntity.ok(budgetUserService.deleteBudgetCategory(user, budgetCategoryId));
    }
    @PutMapping("/edit/budgetCategory")
    public ResponseEntity<BudgetCategoryDTO> editBudgetCategory(
            @AuthenticationPrincipal SavvioUser user,
            @RequestBody BudgetCategoryDTO budgetCategoryDTO
    )
    {
        return ResponseEntity.ok(budgetUserService.updateBudgetCategory( user, budgetCategoryDTO));
    }
}

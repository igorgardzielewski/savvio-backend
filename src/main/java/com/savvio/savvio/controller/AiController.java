package com.savvio.savvio.controller;

import com.savvio.savvio.dto.ai.AiChatRequestDTO;
import com.savvio.savvio.dto.ai.AiChatResponseDTO;
import com.savvio.savvio.exception.BadRequestException;
import com.savvio.savvio.model.Budget;
import com.savvio.savvio.model.Goal;
import com.savvio.savvio.model.SavvioUser;
import com.savvio.savvio.repository.BudgetRepository;
import com.savvio.savvio.repository.GoalRepository;
import com.savvio.savvio.repository.SubscriptionRepostiory;
import com.savvio.savvio.repository.TransactionRepository;
import com.savvio.savvio.repository.UserRepository;
import com.savvio.savvio.service.GeminiService;
import com.savvio.savvio.service.UsageLimitService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

        private final GeminiService geminiService;
        private final UserRepository userRepository;
        private final TransactionRepository transactionRepository;
        private final SubscriptionRepostiory subscriptionRepostiory;
        private final BudgetRepository budgetRepository;
        private final GoalRepository goalRepository;
        private final UsageLimitService usageLimitService;

        @PostMapping("/chat")
        public ResponseEntity<AiChatResponseDTO> chat(
                        @AuthenticationPrincipal SavvioUser user,
                        @RequestBody AiChatRequestDTO dto) {

                SavvioUser managedUser = userRepository.findWithBudgetsById(user.getId())
                                .orElseThrow(() -> new RuntimeException("User not found"));

                if (!usageLimitService.canUseChat(managedUser)) {
                        throw new BadRequestException("chatLimit",
                                        "Daily chat limit reached. Upgrade to premium for unlimited access.");
                }

                var allTransactions = transactionRepository.findAllByUserIdOrderByDateDesc(user.getId());
                var allSubscriptions = subscriptionRepostiory.findAllByUserId(user.getId());
                var currentBudget = managedUser.getCurrentBudget();
                List<Budget> allBudgets = budgetRepository.findAllByUserIdOrderByDateStartDesc(user.getId());
                List<Goal> goals = goalRepository.findByUserIdOrderByCreatedAtDesc(user.getId());

                AiChatResponseDTO response = geminiService.generateChatResponse(
                                managedUser,
                                dto.getMessage(),
                                dto.getHistory(),
                                allTransactions,
                                allSubscriptions,
                                currentBudget,
                                allBudgets,
                                goals);

                usageLimitService.incrementChatUsage(managedUser);

                return ResponseEntity.ok(response);
        }
}

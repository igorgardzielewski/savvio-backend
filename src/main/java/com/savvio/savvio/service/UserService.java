package com.savvio.savvio.service;

import com.savvio.savvio.dto.*;
import com.savvio.savvio.exception.BadRequestException;
import com.savvio.savvio.model.*;
import com.savvio.savvio.repository.BudgetRepository;
import com.savvio.savvio.repository.FamilyMemberRepository;
import com.savvio.savvio.repository.SubscriptionRepostiory;
import com.savvio.savvio.repository.TransactionRepository;
import com.savvio.savvio.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserService {

        private final UserRepository userRepository;
        private final BudgetUserService budgetUserService;
        private final TransactionRepository transactionRepository;
        private final BudgetRepository budgetRepository;
        private final SubscriptionRepostiory subscriptionRepostiory;
        private final FamilyMemberRepository familyMemberRepository;
        private final PasswordEncoder passwordEncoder;

        @Transactional(readOnly = true)
        public UserMeDTO getCurrentUser(SavvioUser user) {
                SavvioUser managedUser = userRepository.findWithBudgetsById(user.getId())
                                .orElseThrow(() -> new RuntimeException("User not found"));

                BudgetResponseDTO currentBudgetDTO = null;
                if (managedUser.getCurrentBudget() != null) {
                        currentBudgetDTO = budgetUserService.convertToDTO(managedUser.getCurrentBudget());
                }

                List<Transaction> lastTransactions = transactionRepository
                                .findTop3ByUserIdOrderByDateDesc(user.getId());

                List<TransactionResponseDTO> lastTransactionsDTO = lastTransactions.stream()
                                .map(t -> {
                                        Budget transactionBudget = budgetRepository.findByTransactionId(t.getId())
                                                        .orElse(null);
                                        return mapTransactionToDTO(t, transactionBudget);
                                })
                                .collect(Collectors.toList());

                List<Budget> allUserBudgets = budgetRepository.findAllByUserIdOrderByDateStartDesc(user.getId());
                List<BudgetSummarySimpleDTO> previousBudgetsDTO = allUserBudgets.stream()
                                .filter(b -> managedUser.getCurrentBudget() == null
                                                || !b.getId().equals(managedUser.getCurrentBudget().getId()))
                                .map(b -> BudgetSummarySimpleDTO.builder()
                                                .id(b.getId())
                                                .dateStart(b.getDateStart())
                                                .dateEnd(b.getDateEnd())
                                                .spent(b.getSpent())
                                                .budgetLimit(b.getBudgetLimit())
                                                .build())
                                .collect(Collectors.toList());

                List<SubscriptionResponseDTO> subscriptions = subscriptionRepostiory.findAllByUserId(user.getId())
                                .stream()
                                .map(this::mapSubscriptionToDTO)
                                .collect(Collectors.toList());

                FamilyResponseDTO familyDTO = buildFamilyDTO(managedUser);

                List<GoalResponseDTO> goalsDTO = managedUser.getGoals() != null
                                ? managedUser.getGoals().stream()
                                                .map(g -> GoalResponseDTO.builder()
                                                                .id(g.getId())
                                                                .name(g.getName())
                                                                .color(g.getColor())
                                                                .amount(g.getAmount())
                                                                .currentAmount(g.getCurrentAmount())
                                                                .icon_sf_symbol(g.getIcon_sf_symbol())
                                                                .startDate(g.getStartDate())
                                                                .endDate(g.getEndDate())
                                                                .createdAt(g.getCreatedAt())
                                                                .updatedAt(g.getUpdatedAt())
                                                                .build())
                                                .collect(Collectors.toList())
                                : List.of();

                return UserMeDTO.builder()
                                .id(managedUser.getId())
                                .email(managedUser.getEmail())
                                .firstName(managedUser.getFirstName())
                                .lastName(managedUser.getLastName())
                                .avatarUrl(managedUser.getAvatarUrl())
                                .dateOfBirth(managedUser.getDateOfBirth())
                                .active(managedUser.isActive())
                                .emailVerified(managedUser.isEmailVerified())
                                .currentBudget(currentBudgetDTO)
                                .previousBudgets(previousBudgetsDTO)
                                .lastTransactions(lastTransactionsDTO)
                                .subscriptions(subscriptions)
                                .aiTutorialWatched(managedUser.isAiTutorialWatched())
                                .premium(managedUser.isPremium())
                                .premiumUntil(managedUser.getPremiumUntil())
                                .dailyChatCount(managedUser.getDailyChatCount())
                                .dailyOcrCount(managedUser.getDailyOcrCount())
                                .dailyChatLimit(managedUser.isPremium() ? -1 : 5)
                                .dailyOcrLimit(managedUser.isPremium() ? -1 : 2)
                                .family(familyDTO)
                                .goals(goalsDTO)
                                .createdAt(managedUser.getCreatedAt())
                                .updatedAt(managedUser.getUpdatedAt())
                                .build();
        }

        private FamilyResponseDTO buildFamilyDTO(SavvioUser user) {
                FamilyMember membership = familyMemberRepository.findByUserId(user.getId()).orElse(null);
                if (membership == null) {
                        return null;
                }

                Family family = membership.getFamily();
                List<FamilyMember> members = familyMemberRepository.findByFamilyId(family.getId());
                Long ownerId = family.getOwner().getId();

                List<FamilyMemberDTO> memberDTOs = members.stream()
                                .map(member -> convertMemberToDTO(member, ownerId))
                                .collect(Collectors.toList());

                return FamilyResponseDTO.builder()
                                .id(family.getId())
                                .inviteCode(ownerId.equals(user.getId()) ? family.getInviteCode() : null)
                                .inviteCodeExpiresAt(
                                                ownerId.equals(user.getId()) ? family.getInviteCodeExpiresAt() : null)
                                .members(memberDTOs)
                                .createdAt(family.getCreatedAt())
                                .build();
        }

        private FamilyMemberDTO convertMemberToDTO(FamilyMember member, Long ownerId) {
                SavvioUser memberUser = member.getUser();
                Budget currentBudget = memberUser.getCurrentBudget();

                Double budgetPercentage = null;
                Double spent = null;
                Double budgetLimit = null;
                List<TransactionResponseDTO> transactions = null;

                if (currentBudget != null && member.getShareLevel() != null) {
                        double limit = currentBudget.getBudgetLimit() != null ? currentBudget.getBudgetLimit() : 0.0;
                        double spentAmount = currentBudget.getSpent() != null ? currentBudget.getSpent() : 0.0;

                        if (limit > 0) {
                                budgetPercentage = (spentAmount / limit) * 100;
                        } else {
                                budgetPercentage = 0.0;
                        }

                        if (member.getShareLevel() == ShareLevel.SUMMARY || member.getShareLevel() == ShareLevel.ALL) {
                                spent = spentAmount;
                                budgetLimit = limit;
                        }

                        if (member.getShareLevel() == ShareLevel.ALL) {
                                List<Transaction> budgetTransactions = transactionRepository
                                                .findAllByBudgetIdOrderByDateDesc(currentBudget.getId());
                                transactions = budgetTransactions.stream()
                                                .map(t -> mapTransactionToDTO(t, currentBudget))
                                                .collect(Collectors.toList());
                        }
                }

                return FamilyMemberDTO.builder()
                                .userId(memberUser.getId())
                                .firstName(memberUser.getFirstName())
                                .lastName(memberUser.getLastName())
                                .shareLevel(member.getShareLevel())
                                .joinedAt(member.getJoinedAt())
                                .isOwner(memberUser.getId().equals(ownerId))
                                .budgetPercentage(budgetPercentage)
                                .spent(spent)
                                .budgetLimit(budgetLimit)
                                .transactions(transactions)
                                .build();
        }

        private SubscriptionResponseDTO mapSubscriptionToDTO(Subscription s) {
                ShopResponseDTO shopDto = null;
                if (s.getShop() != null) {
                        shopDto = ShopResponseDTO.builder()
                                        .id(s.getShop().getId())
                                        .name(s.getShop().getName())
                                        .logoUrl(s.getShop().getLogoUrl())
                                        .categoryId(s.getShop().getCategory() != null
                                                        ? s.getShop().getCategory().getId()
                                                        : null)
                                        .categoryName(s.getShop().getCategory() != null
                                                        ? s.getShop().getCategory().getName()
                                                        : null)
                                        .categoryColor(s.getShop().getCategory() != null
                                                        ? s.getShop().getCategory().getColor()
                                                        : null)
                                        .build();
                }

                List<TransactionResponseDTO> transactionDtos = null;
                if (s.getTransactions() != null) {
                        transactionDtos = s.getTransactions().stream()
                                        .map(t -> {
                                                Budget transactionBudget = budgetRepository
                                                                .findByTransactionId(t.getId()).orElse(null);
                                                return mapTransactionToDTO(t, transactionBudget);
                                        })
                                        .collect(Collectors.toList());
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

        private TransactionResponseDTO mapTransactionToDTO(Transaction t, Budget currentBudget) {
                ShopResponseDTO shopDto = null;
                if (t.getShop() != null) {
                        shopDto = ShopResponseDTO.builder()
                                        .id(t.getShop().getId())
                                        .name(t.getShop().getName())
                                        .logoUrl(t.getShop().getLogoUrl())
                                        .categoryId(t.getShop().getCategory() != null
                                                        ? t.getShop().getCategory().getId()
                                                        : null)
                                        .categoryName(t.getShop().getCategory() != null
                                                        ? t.getShop().getCategory().getName()
                                                        : null)
                                        .categoryColor(t.getShop().getCategory() != null
                                                        ? t.getShop().getCategory().getColor()
                                                        : null)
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

                BudgetSummaryDTO budgetDto = null;
                if (currentBudget != null) {
                        budgetDto = BudgetSummaryDTO.builder()
                                        .id(currentBudget.getId())
                                        .budgetLimit(currentBudget.getBudgetLimit())
                                        .spent(currentBudget.getSpent())
                                        .build();
                }
                BudgetCategoryDTO budgetCategoryDto = null;
                if (t.getBudgetCategory() != null) {
                        budgetCategoryDto = budgetUserService.convertCategoryToDTO(t.getBudgetCategory());
                }
                return TransactionResponseDTO.builder()
                                .id(t.getId())
                                .amount(t.getAmount() != null ? t.getAmount() : 0.0)
                                .date(t.getTransactionDate())
                                .time(t.getTransactionTime())
                                .shop(shopDto)
                                .type(t.getType())
                                .budget(budgetDto)
                                .budgetCategory(t.getBudgetCategory() != null ? budgetCategoryDto : null)
                                .receiptPositions(receiptDtos)
                                .build();
        }

        @Transactional
        public UserNamesDTO updateUser(SavvioUser user, UpdateUserDTO dto) {
                SavvioUser managedUser = userRepository.findById(user.getId())
                                .orElseThrow(() -> new RuntimeException("User not found"));

                if (dto.getFirstName() != null) {
                        managedUser.setFirstName(dto.getFirstName());
                }
                if (dto.getLastName() != null) {
                        managedUser.setLastName(dto.getLastName());
                }

                userRepository.save(managedUser);
                return UserNamesDTO.builder()
                                .firstName(managedUser.getFirstName())
                                .lastName(managedUser.getLastName())
                                .build();
        }

        @Transactional
        public MessageDTO updatePassword(SavvioUser user, UpdatePasswordDTO dto) {
                SavvioUser managedUser = userRepository.findById(user.getId())
                                .orElseThrow(() -> new BadRequestException("user", "User not found"));

                if (!passwordEncoder.matches(dto.getOldPassword(), managedUser.getPassword())) {
                        throw new BadRequestException("oldPassword", "Old password is incorrect");
                }

                validatePassword(dto.getNewPassword());

                managedUser.setPassword(passwordEncoder.encode(dto.getNewPassword()));
                userRepository.save(managedUser);

                return MessageDTO.builder()
                                .message("Password updated successfully")
                                .build();
        }

        private void validatePassword(String password) {
                if (password == null || password.length() < 8) {
                        throw new BadRequestException("newPassword", "Password must be at least 8 characters long");
                }

                long digitCount = password.chars().filter(Character::isDigit).count();
                if (digitCount < 3) {
                        throw new BadRequestException("newPassword", "Password must contain at least 3 digits");
                }
        }

        @Transactional
        public MessageDTO deleteAccount(SavvioUser user, DeleteAccountDTO dto) {
                SavvioUser managedUser = userRepository.findById(user.getId())
                                .orElseThrow(() -> new BadRequestException("user", "User not found"));

                if (!passwordEncoder.matches(dto.getPassword(), managedUser.getPassword())) {
                        throw new BadRequestException("password", "Password is incorrect");
                }

                managedUser.setCurrentBudget(null);
                userRepository.save(managedUser);

                userRepository.delete(managedUser);

                return MessageDTO.builder()
                                .message("Account deleted successfully")
                                .build();
        }

        public MessageDTO setAiTutorialWatched(SavvioUser user) {
                SavvioUser managedUser = userRepository.findById(user.getId())
                                .orElseThrow(() -> new RuntimeException("User not found"));
                managedUser.setAiTutorialWatched(true);
                userRepository.save(managedUser);
                return MessageDTO.builder()
                                .message("Success")
                                .build();
        }
}
package com.savvio.savvio.service;

import com.savvio.savvio.dto.FamilyMemberDTO;
import com.savvio.savvio.dto.FamilyResponseDTO;
import com.savvio.savvio.dto.TransactionResponseDTO;
import com.savvio.savvio.dto.ShopResponseDTO;
import com.savvio.savvio.model.*;
import com.savvio.savvio.repository.FamilyMemberRepository;
import com.savvio.savvio.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FamilyNotificationService {

    private final SimpMessagingTemplate messagingTemplate;
    private final FamilyMemberRepository familyMemberRepository;
    private final TransactionRepository transactionRepository;

    public void notifyFamilyUpdate(Long familyId) {
        List<FamilyMember> members = familyMemberRepository.findByFamilyId(familyId);
        if (members.isEmpty()) {
            return;
        }

        Family family = members.get(0).getFamily();
        Long ownerId = family.getOwner().getId();

        List<FamilyMemberDTO> memberDTOs = members.stream()
                .map(member -> convertMemberToDTO(member, ownerId))
                .collect(Collectors.toList());

        FamilyResponseDTO familyDTO = FamilyResponseDTO.builder()
                .id(family.getId())
                .members(memberDTOs)
                .createdAt(family.getCreatedAt())
                .build();

        messagingTemplate.convertAndSend("/topic/family/" + familyId, familyDTO);
    }

    public void notifyUserFamilyUpdate(Long userId) {
        FamilyMember membership = familyMemberRepository.findByUserId(userId).orElse(null);
        if (membership != null) {
            notifyFamilyUpdate(membership.getFamily().getId());
        }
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
                        .map(this::mapTransactionToDTO)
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

    private TransactionResponseDTO mapTransactionToDTO(Transaction t) {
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

        return TransactionResponseDTO.builder()
                .id(t.getId())
                .amount(t.getAmount() != null ? t.getAmount() : 0.0)
                .date(t.getTransactionDate())
                .time(t.getTransactionTime())
                .shop(shopDto)
                .type(t.getType())
                .build();
    }
}

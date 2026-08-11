package com.savvio.savvio.service;

import com.savvio.savvio.dto.*;
import com.savvio.savvio.exception.BadRequestException;
import com.savvio.savvio.model.*;
import com.savvio.savvio.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FamilyService {

    private final FamilyRepository familyRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final UserRepository userRepository;
    private final TransactionRepository transactionRepository;
    private final FamilyNotificationService familyNotificationService;

    private static final int MAX_FAMILY_MEMBERS = 6;
    private static final int INVITE_CODE_VALIDITY_MINUTES = 15;

    @Transactional
    public FamilyResponseDTO createFamily(SavvioUser user, CreateFamilyDTO dto) {
        SavvioUser managedUser = userRepository.findById(user.getId())
                .orElseThrow(() -> new BadRequestException("user", "User not found"));

        if (!managedUser.isPremium()) {
            throw new BadRequestException("premium", "Only premium users can create a family");
        }

        if (familyRepository.findByOwnerId(user.getId()).isPresent()) {
            throw new BadRequestException("family", "You already have a family");
        }

        if (familyMemberRepository.existsByUserId(user.getId())) {
            throw new BadRequestException("family", "You are already a member of a family");
        }

        Family family = Family.builder()
                .owner(managedUser)
                .inviteCode(generateInviteCode())
                .inviteCodeExpiresAt(LocalDateTime.now().plusMinutes(INVITE_CODE_VALIDITY_MINUTES))
                .build();

        family = familyRepository.save(family);

        FamilyMember ownerMember = FamilyMember.builder()
                .family(family)
                .user(managedUser)
                .shareLevel(dto.getShareLevel() != null ? dto.getShareLevel() : ShareLevel.NONE)
                .build();

        familyMemberRepository.save(ownerMember);

        return convertToResponseDTO(family, user);
    }

    @Transactional
    public InviteCodeResponseDTO generateNewInviteCode(SavvioUser user) {
        Family family = familyRepository.findByOwnerId(user.getId())
                .orElseThrow(() -> new BadRequestException("family", "You don't own a family"));
        if (family.getInviteCodeExpiresAt() != null && family.getInviteCodeExpiresAt().isAfter(LocalDateTime.now())) {
            return InviteCodeResponseDTO.builder()
                    .inviteCode(family.getInviteCode())
                    .expiresAt(family.getInviteCodeExpiresAt())
                    .build();
        }
        family.setInviteCode(generateInviteCode());
        family.setInviteCodeExpiresAt(LocalDateTime.now().plusMinutes(INVITE_CODE_VALIDITY_MINUTES));
        familyRepository.save(family);

        return InviteCodeResponseDTO.builder()
                .inviteCode(family.getInviteCode())
                .expiresAt(family.getInviteCodeExpiresAt())
                .build();
    }

    @Transactional
    public FamilyResponseDTO joinFamily(SavvioUser user, JoinFamilyDTO dto) {
        SavvioUser managedUser = userRepository.findById(user.getId())
                .orElseThrow(() -> new BadRequestException("user", "User not found"));

        if (familyMemberRepository.existsByUserId(user.getId())) {
            throw new BadRequestException("family", "You are already a member of a family");
        }

        Family family = familyRepository.findByInviteCode(dto.getInviteCode())
                .orElseThrow(() -> new BadRequestException("inviteCode", "Invalid invite code"));

        if (family.getInviteCodeExpiresAt() == null ||
                family.getInviteCodeExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("inviteCode", "Invite code has expired");
        }

        int memberCount = familyMemberRepository.countByFamilyId(family.getId());
        if (memberCount >= MAX_FAMILY_MEMBERS) {
            throw new BadRequestException("family", "Family is full (max 6 members)");
        }

        FamilyMember member = FamilyMember.builder()
                .family(family)
                .user(managedUser)
                .shareLevel(dto.getShareLevel() != null ? dto.getShareLevel() : ShareLevel.NONE)
                .build();

        familyMemberRepository.save(member);

        familyNotificationService.notifyFamilyUpdate(family.getId());

        return convertToResponseDTO(family, user);
    }

    @Transactional(readOnly = true)
    public FamilyResponseDTO getFamily(SavvioUser user) {
        Family family = familyRepository.findByOwnerId(user.getId()).orElse(null);

        if (family == null) {
            FamilyMember membership = familyMemberRepository.findByUserId(user.getId())
                    .orElseThrow(() -> new BadRequestException("family", "You are not a member of any family"));
            family = membership.getFamily();
        }

        return convertToResponseDTO(family, user);
    }

    private FamilyResponseDTO convertToResponseDTO(Family family, SavvioUser requestingUser) {
        List<FamilyMember> members = familyMemberRepository.findByFamilyId(family.getId());

        List<FamilyMemberDTO> memberDTOs = members.stream()
                .map(member -> convertMemberToDTO(member, family.getOwner().getId()))
                .collect(Collectors.toList());

        return FamilyResponseDTO.builder()
                .id(family.getId())
                .inviteCode(family.getOwner().getId().equals(requestingUser.getId()) ? family.getInviteCode() : null)
                .inviteCodeExpiresAt(
                        family.getOwner().getId().equals(requestingUser.getId()) ? family.getInviteCodeExpiresAt()
                                : null)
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

    @Transactional
    public MessageDTO removeMember(SavvioUser user, Long targetUserId) {
        FamilyMember userMember = familyMemberRepository.findByUserId(user.getId())
                .orElseThrow(() -> new BadRequestException("family", "You are not a member of any family"));

        Family family = userMember.getFamily();
        boolean isOwner = family.getOwner().getId().equals(user.getId());

        if (user.getId().equals(targetUserId)) {
            if (isOwner) {
                familyMemberRepository.deleteAll(familyMemberRepository.findByFamilyId(family.getId()));
                familyRepository.delete(family);
                return MessageDTO.builder().message("Family deleted successfully").build();
            } else {
                Long familyIdToNotify = family.getId();
                familyMemberRepository.delete(userMember);
                familyNotificationService.notifyFamilyUpdate(familyIdToNotify);
                return MessageDTO.builder().message("You have left the family").build();
            }
        }

        if (!isOwner) {
            throw new BadRequestException("permission", "Only the family owner can remove members");
        }

        FamilyMember targetMember = familyMemberRepository.findByUserId(targetUserId)
                .orElseThrow(() -> new BadRequestException("user", "User is not a member of this family"));

        if (!targetMember.getFamily().getId().equals(family.getId())) {
            throw new BadRequestException("user", "User is not a member of this family");
        }

        familyMemberRepository.delete(targetMember);
        familyNotificationService.notifyFamilyUpdate(family.getId());
        return MessageDTO.builder().message("Member removed successfully").build();
    }

    @Transactional
    public FamilyMemberDTO updateShareLevel(SavvioUser user, ShareLevel shareLevel) {
        FamilyMember member = familyMemberRepository.findByUserId(user.getId())
                .orElseThrow(() -> new BadRequestException("family", "You are not a member of any family"));

        member.setShareLevel(shareLevel);
        familyMemberRepository.save(member);

        familyNotificationService.notifyFamilyUpdate(member.getFamily().getId());

        return convertMemberToDTO(member, member.getFamily().getOwner().getId());
    }

    private String generateInviteCode() {
        return UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }
}

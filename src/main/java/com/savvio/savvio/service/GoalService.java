package com.savvio.savvio.service;

import com.savvio.savvio.dto.GoalCreateDTO;
import com.savvio.savvio.dto.GoalDepositDTO;
import com.savvio.savvio.dto.GoalHistoryDTO;
import com.savvio.savvio.dto.GoalResponseDTO;
import com.savvio.savvio.exception.BadRequestException;
import com.savvio.savvio.model.Goal;
import com.savvio.savvio.model.GoalHistory;
import com.savvio.savvio.model.SavvioUser;
import com.savvio.savvio.repository.GoalHistoryRepository;
import com.savvio.savvio.repository.GoalRepository;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class GoalService {
    private final GoalRepository goalRepository;
    private final GoalHistoryRepository goalHistoryRepository;

    public List<GoalResponseDTO> getUserGoals(SavvioUser user) {
        return user.getGoals().stream()
                .map(this::toResponseDTO)
                .collect(Collectors.toList());
    }

    public GoalResponseDTO getGoalById(Long id, SavvioUser user) {
        Goal goal = goalRepository.findById(id)
                .orElseThrow(() -> new BadRequestException("Goal not found"));

        if (!goal.getUser().getId().equals(user.getId())) {
            throw new BadRequestException("Goal does not belong to user");
        }

        return toResponseDTO(goal);
    }

    @Transactional
    public GoalResponseDTO createGoal(GoalCreateDTO dto, SavvioUser user) {
        Goal goal = Goal.builder()
                .name(dto.getName())
                .amount(dto.getAmount())
                .currentAmount(dto.getCurrentAmount() != null ? dto.getCurrentAmount() : 0.0)
                .icon_sf_symbol(dto.getIcon_sf_symbol())
                .color(dto.getColor())
                .startDate(dto.getStartDate())
                .endDate(dto.getEndDate())
                .user(user)
                .build();

        Goal saved = goalRepository.save(goal);

        if (saved.getCurrentAmount() != null && saved.getCurrentAmount() > 0) {
            GoalHistory history = GoalHistory.builder()
                    .goal(saved)
                    .amount(saved.getCurrentAmount())
                    .previousAmount(0.0)
                    .newAmount(saved.getCurrentAmount())
                    .note("Initial deposit")
                    .build();
            goalHistoryRepository.save(history);
        }

        return toResponseDTO(saved);
    }

    @Transactional
    public GoalResponseDTO updateGoal(Long id, GoalCreateDTO dto, SavvioUser user) {
        Goal goal = goalRepository.findById(id)
                .orElseThrow(() -> new BadRequestException("Goal not found"));

        if (!goal.getUser().getId().equals(user.getId())) {
            throw new BadRequestException("Goal does not belong to user");
        }

        goal.setName(dto.getName());
        goal.setAmount(dto.getAmount());
        goal.setCurrentAmount(dto.getCurrentAmount());
        goal.setIcon_sf_symbol(dto.getIcon_sf_symbol());
        goal.setColor(dto.getColor());
        goal.setStartDate(dto.getStartDate());
        goal.setEndDate(dto.getEndDate());

        Goal saved = goalRepository.save(goal);
        return toResponseDTO(saved);
    }

    @Transactional
    public GoalResponseDTO deposit(Long id, GoalDepositDTO dto, SavvioUser user) {
        Goal goal = goalRepository.findById(id)
                .orElseThrow(() -> new BadRequestException("Goal not found"));

        if (!goal.getUser().getId().equals(user.getId())) {
            throw new BadRequestException("Goal does not belong to user");
        }

        Double previousAmount = goal.getCurrentAmount() != null ? goal.getCurrentAmount() : 0.0;
        Double newAmount = previousAmount + dto.getAmount();

        goal.setCurrentAmount(newAmount);
        Goal saved = goalRepository.save(goal);

        GoalHistory history = GoalHistory.builder()
                .goal(saved)
                .amount(dto.getAmount())
                .previousAmount(previousAmount)
                .newAmount(newAmount)
                .note(dto.getNote())
                .build();
        goalHistoryRepository.save(history);

        return toResponseDTO(saved);
    }

    public List<GoalHistoryDTO> getGoalHistory(Long goalId, SavvioUser user) {
        Goal goal = goalRepository.findById(goalId)
                .orElseThrow(() -> new BadRequestException("Goal not found"));

        if (!goal.getUser().getId().equals(user.getId())) {
            throw new BadRequestException("Goal does not belong to user");
        }

        return goalHistoryRepository.findByGoalIdOrderByCreatedAtDesc(goalId).stream()
                .map(this::toHistoryDTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public void deleteGoal(Long id, SavvioUser user) {
        Goal goal = goalRepository.findById(id)
                .orElseThrow(() -> new BadRequestException("Goal not found"));

        if (!goal.getUser().getId().equals(user.getId())) {
            throw new BadRequestException("Goal does not belong to user");
        }

        goalRepository.delete(goal);
    }

    private GoalResponseDTO toResponseDTO(Goal goal) {
        return GoalResponseDTO.builder()
                .id(goal.getId())
                .name(goal.getName())
                .color(goal.getColor())
                .amount(goal.getAmount())
                .currentAmount(goal.getCurrentAmount())
                .icon_sf_symbol(goal.getIcon_sf_symbol())
                .startDate(goal.getStartDate())
                .endDate(goal.getEndDate())
                .createdAt(goal.getCreatedAt())
                .updatedAt(goal.getUpdatedAt())
                .build();
    }

    private GoalHistoryDTO toHistoryDTO(GoalHistory history) {
        return GoalHistoryDTO.builder()
                .id(history.getId())
                .amount(history.getAmount())
                .previousAmount(history.getPreviousAmount())
                .newAmount(history.getNewAmount())
                .note(history.getNote())
                .createdAt(history.getCreatedAt())
                .build();
    }
}

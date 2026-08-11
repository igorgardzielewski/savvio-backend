package com.savvio.savvio.controller;

import com.savvio.savvio.dto.GoalCreateDTO;
import com.savvio.savvio.dto.GoalDepositDTO;
import com.savvio.savvio.dto.GoalHistoryDTO;
import com.savvio.savvio.dto.GoalResponseDTO;
import com.savvio.savvio.dto.MessageDTO;
import com.savvio.savvio.model.SavvioUser;
import com.savvio.savvio.service.GoalService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/goals")
@RequiredArgsConstructor
public class GoalController {
    private final GoalService goalService;

    @GetMapping
    public ResponseEntity<List<GoalResponseDTO>> getGoals(@AuthenticationPrincipal SavvioUser user) {
        return ResponseEntity.ok(goalService.getUserGoals(user));
    }

    @GetMapping("/{id}")
    public ResponseEntity<GoalResponseDTO> getGoal(@PathVariable Long id, @AuthenticationPrincipal SavvioUser user) {
        return ResponseEntity.ok(goalService.getGoalById(id, user));
    }

    @PostMapping
    public ResponseEntity<GoalResponseDTO> createGoal(
            @Valid @RequestBody GoalCreateDTO dto,
            @AuthenticationPrincipal SavvioUser user) {
        return ResponseEntity.ok(goalService.createGoal(dto, user));
    }

    @PutMapping("/{id}")
    public ResponseEntity<GoalResponseDTO> updateGoal(
            @PathVariable Long id,
            @Valid @RequestBody GoalCreateDTO dto,
            @AuthenticationPrincipal SavvioUser user) {
        return ResponseEntity.ok(goalService.updateGoal(id, dto, user));
    }

    @PostMapping("/{id}/deposit")
    public ResponseEntity<GoalResponseDTO> deposit(
            @PathVariable Long id,
            @Valid @RequestBody GoalDepositDTO dto,
            @AuthenticationPrincipal SavvioUser user) {
        return ResponseEntity.ok(goalService.deposit(id, dto, user));
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<List<GoalHistoryDTO>> getHistory(
            @PathVariable Long id,
            @AuthenticationPrincipal SavvioUser user) {
        return ResponseEntity.ok(goalService.getGoalHistory(id, user));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<MessageDTO> deleteGoal(@PathVariable Long id, @AuthenticationPrincipal SavvioUser user) {
        goalService.deleteGoal(id, user);
        return ResponseEntity.ok(new MessageDTO("Goal deleted successfully"));
    }
}

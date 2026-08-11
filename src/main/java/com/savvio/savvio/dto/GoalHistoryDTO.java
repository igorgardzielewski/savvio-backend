package com.savvio.savvio.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GoalHistoryDTO {
    private Long id;
    private Double amount;
    private Double previousAmount;
    private Double newAmount;
    private String note;
    private LocalDateTime createdAt;
}

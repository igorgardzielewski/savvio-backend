package com.savvio.savvio.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BudgetResponseDTO {
    private Long id;
    private Double budgetLimit;
    private Double spent;
    private Date dateStart;
    private Date dateEnd;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<BudgetCategoryDTO> budgetCategories;
}


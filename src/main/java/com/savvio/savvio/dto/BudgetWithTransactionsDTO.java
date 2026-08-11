package com.savvio.savvio.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;
import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BudgetWithTransactionsDTO {
    private Long id;
    private Double budgetLimit;
    private Double spent;
    private Date dateStart;
    private Date dateEnd;
    private List<BudgetCategoryDTO> budgetCategories;
    private Map<String, List<TransactionResponseDTO>> transactions;
}


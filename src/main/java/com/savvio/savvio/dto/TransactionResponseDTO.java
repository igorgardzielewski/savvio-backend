package com.savvio.savvio.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import com.savvio.savvio.model.TransactionType;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransactionResponseDTO {
    private Long id;
    private double amount;
    private LocalDate date;
    private TransactionType type;
    private LocalTime time;
    private ShopResponseDTO shop;
    private BudgetSummaryDTO budget;
    private BudgetCategoryDTO budgetCategory;
    private List<ReceiptPositionResponseDTO> receiptPositions;
}

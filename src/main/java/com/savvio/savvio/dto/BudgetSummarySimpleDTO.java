package com.savvio.savvio.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BudgetSummarySimpleDTO {
    private Long id;
    private Date dateStart;
    private Date dateEnd;
    private Double spent;
    private Double budgetLimit;
}


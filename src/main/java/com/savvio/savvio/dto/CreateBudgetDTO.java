package com.savvio.savvio.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateBudgetDTO {
    private boolean takeOldBudget;
    private boolean useAI;
    @NotNull
    @NotEmpty
    private Date dateEnd;
}


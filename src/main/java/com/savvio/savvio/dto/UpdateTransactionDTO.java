package com.savvio.savvio.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class UpdateTransactionDTO {

    private Long budgetCategoryId;
    private Long shopId;
    private Double amount;
    @NotNull
    private String date;

    @JsonDeserialize(using = TimeDTODeserializer.class)
    private TimeDTO time;

    private List<ReceiptPositionDTO> receiptPositions;

    @Data
    public static class ReceiptPositionDTO {
        private Long id;
        @NotEmpty
        private String name;

        @NotNull
        private Double quantity;

        @NotNull
        private String unit;

        @NotNull
        private Double totalItemPrice;
    }
}

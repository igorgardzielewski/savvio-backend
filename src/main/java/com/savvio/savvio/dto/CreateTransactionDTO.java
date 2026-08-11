package com.savvio.savvio.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.savvio.savvio.model.Unit;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class CreateTransactionDTO {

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
        @NotEmpty
        private String name;

        @NotNull
        private Double quantity;

        @NotNull
        private String unit;

        @NotNull
        private Double totalItemPrice;
    }
    private String type;
}
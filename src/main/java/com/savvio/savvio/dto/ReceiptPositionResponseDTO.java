package com.savvio.savvio.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReceiptPositionResponseDTO {
    private Long id;
    private String name;
    private Double quantity;
    private String unit;
    private Double totalItemPrice;
}


package com.savvio.savvio.dto;

import com.savvio.savvio.model.Unit;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GeminiReceiptPositionDataDTO {
    private String name;
    private String unit;
    private String quantity;
    private String unitPrice;
    private String totalRowPrice;
}

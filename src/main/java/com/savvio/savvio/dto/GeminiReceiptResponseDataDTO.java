package com.savvio.savvio.dto;

import com.savvio.savvio.model.ReceiptPosition;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GeminiReceiptResponseDataDTO {
    private String shopName;
    private String date;
    private String time;
    private String amount;
    private List<GeminiReceiptPositionDataDTO> receiptPositions;
}

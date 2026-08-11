package com.savvio.savvio.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GeminiReceiptResponseDTO {
    private String status;
    private String errorMessage;
    private GeminiReceiptResponseDataDTO data;
}

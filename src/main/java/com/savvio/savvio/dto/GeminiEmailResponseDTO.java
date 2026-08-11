package com.savvio.savvio.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GeminiEmailResponseDTO {
    private String shopName;
    private String totalAmount;
    private String currency;
    private String date;
    private String transactionTime;
    private String transactionId;
    private String renewDate;
    private String startDate;
    @JsonProperty("isTransaction")
    private boolean transaction;

    @JsonProperty("isSubscription")
    private boolean subscription;

    public boolean isTransaction() {
        return transaction;
    }

    public boolean isSubscription() {
        return subscription;
    }

    public static GeminiEmailResponseDTO empty() {
        return GeminiEmailResponseDTO.builder()
                .shopName("")
                .totalAmount("0.00")
                .currency("")
                .date("")
                .renewDate("")
                .startDate("")
                .transactionTime("")
                .transaction(false)
                .subscription(false)
                .transactionId("")
                .build();
    }
}
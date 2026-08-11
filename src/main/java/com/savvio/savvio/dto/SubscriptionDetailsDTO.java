package com.savvio.savvio.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionDetailsDTO {
    private String status;
    private LocalDateTime currentPeriodEnd;
    private boolean cancelAtPeriodEnd;
    private String planName;
    private Double planPrice;
    private String planInterval;
}

package com.savvio.savvio.dto;

import com.savvio.savvio.model.SubscriptionPeriod;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.List;
import java.time.LocalDate;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class SubscriptionResponseDTO {
    private Long id;
    private ShopResponseDTO shop;
    private String color;
    private Double price;
    private LocalDate paymentDate;
    private SubscriptionPeriod period;
    private boolean shouldNotify;
    private List<TransactionResponseDTO> transactions;
}

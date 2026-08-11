package com.savvio.savvio.dto;

import com.savvio.savvio.model.SubscriptionPeriod;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class SubscriptionAddDTO {
    @NotEmpty
    @NotNull
    Long shopId;

    String nextPayment;

    @NotEmpty
    @NotNull
    Double price;

    @NotEmpty
    @NotNull
    Boolean shouldNotify;

    @NotEmpty
    @NotNull
    SubscriptionPeriod period;

    @NotEmpty
    @NotNull
    String color;
}

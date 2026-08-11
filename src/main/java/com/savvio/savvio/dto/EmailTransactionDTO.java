package com.savvio.savvio.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailTransactionDTO {
    private String shopName;
    private Double amount;
    private LocalDate date;
    private LocalTime time;
    private String emailId;
    private String subject;
    private String senderEmail;
}


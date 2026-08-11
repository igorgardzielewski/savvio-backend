package com.savvio.savvio.dto;

import com.savvio.savvio.model.ShareLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FamilyMemberDTO {
    private Long userId;
    private String firstName;
    private String lastName;
    private ShareLevel shareLevel;
    private LocalDateTime joinedAt;
    private boolean isOwner;

    private Double budgetPercentage;
    private Double spent;
    private Double budgetLimit;
    private List<TransactionResponseDTO> transactions;
}

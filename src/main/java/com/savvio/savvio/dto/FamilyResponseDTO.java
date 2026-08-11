package com.savvio.savvio.dto;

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
public class FamilyResponseDTO {
    private Long id;
    private String inviteCode;
    private LocalDateTime inviteCodeExpiresAt;
    private List<FamilyMemberDTO> members;
    private LocalDateTime createdAt;
}

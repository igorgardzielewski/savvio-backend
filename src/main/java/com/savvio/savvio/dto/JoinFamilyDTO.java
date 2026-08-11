package com.savvio.savvio.dto;

import com.savvio.savvio.model.ShareLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JoinFamilyDTO {
    private String inviteCode;
    private ShareLevel shareLevel;
}

package com.savvio.savvio.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.Instant;

@Data
public class GoogleSignInDTO {
    @NotBlank(message = "ID token is required")
    private String idToken;

    private String accessToken;

    private String refreshToken;

    private Instant tokenExpiry;

    private boolean gmailAccessGranted;
}


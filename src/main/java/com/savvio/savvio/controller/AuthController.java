package com.savvio.savvio.controller;

import com.savvio.savvio.dto.AuthResponseDTO;
import com.savvio.savvio.dto.GoogleSignInDTO;
import com.savvio.savvio.dto.ResendVerificationDTO;
import com.savvio.savvio.dto.UserLoginDTO;
import com.savvio.savvio.dto.UserRegisterDTO;
import com.savvio.savvio.dto.VerifyEmailDTO;
import com.savvio.savvio.model.SavvioUser;
import com.savvio.savvio.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public ResponseEntity<AuthResponseDTO> register(@Valid @RequestBody UserRegisterDTO dto) {
        return ResponseEntity.ok(authService.register(dto));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponseDTO> login(@Valid @RequestBody UserLoginDTO dto) {
        return ResponseEntity.ok(authService.login(dto));
    }

    @PostMapping("/verify-email")
    public ResponseEntity<Map<String, String>> verifyEmail(@Valid @RequestBody VerifyEmailDTO dto) {
        authService.verifyEmail(dto);
        return ResponseEntity.ok(Map.of("message", "Email verified successfully"));
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<Map<String, String>> resendVerification(@Valid @RequestBody ResendVerificationDTO dto) {
        authService.resendVerificationCode(dto);
        return ResponseEntity.ok(Map.of("message", "Verification code sent"));
    }

    @PostMapping("/google-signin")
    public ResponseEntity<AuthResponseDTO> googleSignIn(@Valid @RequestBody GoogleSignInDTO dto) {
        return ResponseEntity.ok(authService.googleSignIn(dto));
    }

    @PostMapping("/refresh-token")
    public ResponseEntity<AuthResponseDTO> refreshToken(@AuthenticationPrincipal SavvioUser user) {
        return ResponseEntity.ok(authService.refreshToken(user));
    }
}

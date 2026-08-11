package com.savvio.savvio.service;

import com.savvio.savvio.dto.*;
import com.savvio.savvio.exception.BadRequestException;
import com.savvio.savvio.model.EmailVerify;
import com.savvio.savvio.model.GoogleAccess;
import com.savvio.savvio.model.SavvioUser;
import com.savvio.savvio.repository.EmailVerifyRepository;
import com.savvio.savvio.repository.GoogleAccessRepository;
import com.savvio.savvio.repository.UserRepository;
import com.savvio.savvio.security.JwtUtil;
import com.google.api.client.googleapis.auth.oauth2.GoogleTokenResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Random;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final EmailService emailService;
    private final EmailVerifyRepository emailVerifyRepository;
    private final RateLimitService rateLimitService;
    private final UserService userService;
    private final GoogleTokenVerifierService googleTokenVerifierService;
    private final GoogleAccessRepository googleAccessRepository;
    private final GoogleTokenRefreshService googleTokenRefreshService;

    @Transactional
    public AuthResponseDTO register(UserRegisterDTO dto) {
        if (!dto.getPassword().equals(dto.getMatchPassword())) {
            throw new BadRequestException("password", "Passwords do not match");
        }

        if (userRepository.existsByEmail(dto.getEmail())) {
            throw new BadRequestException("email", "Email already exists");
        }

        validatePassword(dto.getPassword());

        SavvioUser user = new SavvioUser();
        user.setEmail(dto.getEmail());
        user.setFirstName(dto.getFirstName());
        user.setLastName(dto.getLastName());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setDateOfBirth(dto.getDateOfBirth());

        user = userRepository.save(user);

        String verificationCode = generateVerificationCode();
        EmailVerify emailVerify = EmailVerify.builder()
                .user(user)
                .verificationCode(verificationCode)
                .build();
        emailVerifyRepository.save(emailVerify);
        emailService.sendVerificationEmail(user.getEmail(), verificationCode);

        rateLimitService.recordRequest(user.getEmail());

        String token = jwtUtil.generateToken(user.getEmail(), user.getId());
        UserMeDTO userMeDTO = userService.getCurrentUser(user);

        return new AuthResponseDTO(token, userMeDTO);
    }

    public void verifyEmail(VerifyEmailDTO dto) {
        SavvioUser user = userRepository.findByEmail(dto.getEmail())
                .orElseThrow(() -> new BadRequestException("email", "User not found"));

        EmailVerify emailVerify = emailVerifyRepository
                .findByUserAndVerificationCodeAndVerifiedFalseAndExpiresAtAfter(
                        user,
                        dto.getVerificationCode(),
                        LocalDateTime.now())
                .orElseThrow(() -> new BadRequestException("verificationCode", "Invalid or expired verification code"));

        emailVerify.setVerified(true);
        emailVerifyRepository.save(emailVerify);

        user.setEmailVerified(true);
        userRepository.save(user);
    }

    public void resendVerificationCode(ResendVerificationDTO dto) {
        SavvioUser user = userRepository.findByEmail(dto.getEmail())
                .orElseThrow(() -> new BadRequestException("email", "User not found"));

        if (user.isEmailVerified()) {
            throw new BadRequestException("email", "Email already verified");
        }

        if (!rateLimitService.canRequest(dto.getEmail())) {
            long remainingSeconds = rateLimitService.getRemainingCooldownSeconds(dto.getEmail());
            long minutes = remainingSeconds / 60;
            long seconds = remainingSeconds % 60;
            throw new BadRequestException("email",
                    String.format("Please wait %d minutes and %d seconds before requesting a new code", minutes,
                            seconds));
        }

        String verificationCode = generateVerificationCode();
        EmailVerify emailVerify = EmailVerify.builder()
                .user(user)
                .verificationCode(verificationCode)
                .build();
        emailVerifyRepository.save(emailVerify);
        emailService.sendVerificationEmail(user.getEmail(), verificationCode);

        rateLimitService.recordRequest(dto.getEmail());
    }

    private String generateVerificationCode() {
        Random random = new Random();
        int code = 100000 + random.nextInt(900000);
        return String.valueOf(code);
    }

    @Transactional
    public AuthResponseDTO login(UserLoginDTO dto) {
        SavvioUser user = userRepository.findByEmail(dto.getEmail())
                .orElseThrow(() -> new BadRequestException("", "Invalid credentials"));

        if (!passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            throw new BadRequestException("", "Invalid credentials");
        }

        String token = jwtUtil.generateToken(user.getEmail(), user.getId());

        UserMeDTO userMeDTO = userService.getCurrentUser(user);
        return new AuthResponseDTO(token, userMeDTO);
    }

    @Transactional
    public AuthResponseDTO googleSignIn(GoogleSignInDTO dto) {
        try {
            com.google.api.client.googleapis.auth.oauth2.GoogleIdToken.Payload payload = googleTokenVerifierService
                    .verifyIdToken(dto.getIdToken());

            String googleId = payload.getSubject();
            String email = payload.getEmail();
            String firstName = (String) payload.get("given_name");
            String lastName = (String) payload.get("family_name");
            String photoUrl = (String) payload.get("picture");

            SavvioUser user = userRepository.findByGoogleId(googleId)
                    .or(() -> userRepository.findByEmail(email))
                    .orElse(null);

            if (user == null) {
                user = SavvioUser.builder()
                        .email(email)
                        .googleId(googleId)
                        .firstName(firstName != null ? firstName : "")
                        .lastName(lastName != null ? lastName : "")
                        .avatarUrl(photoUrl)
                        .emailVerified(true)
                        .active(true)
                        .build();
                user = userRepository.save(user);
            } else {
                boolean updated = false;

                if (user.getGoogleId() == null) {
                    user.setGoogleId(googleId);
                    updated = true;
                }
                if (user.getAvatarUrl() == null && photoUrl != null) {
                    user.setAvatarUrl(photoUrl);
                    updated = true;
                }
                if (!user.isEmailVerified()) {
                    user.setEmailVerified(true);
                    updated = true;
                }

                if (updated) {
                    user = userRepository.save(user);
                }
            }
            if (dto.getAccessToken() != null || dto.getRefreshToken() != null) {
                final SavvioUser finalUser = user;
                GoogleAccess googleAccess = googleAccessRepository.findByUserId(user.getId())
                        .orElseGet(() -> GoogleAccess.builder()
                                .user(finalUser)
                                .googleId(googleId)
                                .build());

                if (dto.getRefreshToken() != null && !dto.getRefreshToken().isEmpty()) {
                    try {
                        log.info("Exchanging serverAuthCode for tokens...");
                        GoogleTokenResponse tokenResponse = googleTokenRefreshService
                                .exchangeAuthCodeForTokens(dto.getRefreshToken());

                        googleAccess.setAccessToken(tokenResponse.getAccessToken());
                        googleAccess.setRefreshToken(tokenResponse.getRefreshToken());
                        googleAccess.setTokenExpiry(Instant.now().plusSeconds(
                                tokenResponse.getExpiresInSeconds() != null ? tokenResponse.getExpiresInSeconds()
                                        : 3600));
                        googleAccess.setGmailAccessGranted(dto.isGmailAccessGranted());

                        log.info("Tokens obtained successfully. Has refresh token: {}",
                                tokenResponse.getRefreshToken() != null);
                    } catch (Exception e) {
                        log.warn("Failed to exchange auth code, using provided tokens: {}", e.getMessage());
                        googleAccess.setAccessToken(dto.getAccessToken());
                        googleAccess.setRefreshToken(dto.getRefreshToken());
                        googleAccess.setTokenExpiry(dto.getTokenExpiry());
                        googleAccess.setGmailAccessGranted(dto.isGmailAccessGranted());
                    }
                } else {
                    googleAccess.setAccessToken(dto.getAccessToken());
                    googleAccess.setTokenExpiry(dto.getTokenExpiry());
                    googleAccess.setGmailAccessGranted(dto.isGmailAccessGranted());
                }

                googleAccessRepository.save(googleAccess);
            }

            String token = jwtUtil.generateToken(user.getEmail(), user.getId());
            UserMeDTO userMeDTO = userService.getCurrentUser(user);

            return new AuthResponseDTO(token, userMeDTO);

        } catch (java.security.GeneralSecurityException | java.io.IOException e) {
            throw new BadRequestException("idToken", "Invalid Google ID token: " + e.getMessage());
        }
    }

    private void validatePassword(String password) {
        if (password == null || password.length() < 8) {
            throw new BadRequestException("password", "Password must be at least 8 characters long");
        }

        long digitCount = password.chars().filter(Character::isDigit).count();
        if (digitCount < 3) {
            throw new BadRequestException("password", "Password must contain at least 3 digits");
        }
    }

    public AuthResponseDTO refreshToken(SavvioUser user) {
        String token = jwtUtil.generateToken(user.getEmail(), user.getId());
        UserMeDTO userMeDTO = userService.getCurrentUser(user);
        return new AuthResponseDTO(token, userMeDTO);
    }
}

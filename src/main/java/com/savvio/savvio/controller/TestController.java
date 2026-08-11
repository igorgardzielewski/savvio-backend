package com.savvio.savvio.controller;

import com.savvio.savvio.dto.EmailTransactionDTO;
import com.savvio.savvio.dto.GeminiEmailResponseDTO;
import com.savvio.savvio.dto.GeminiReceiptResponseDTO;
import com.savvio.savvio.model.GoogleAccess;
import com.savvio.savvio.repository.GoogleAccessRepository;
import com.savvio.savvio.service.GeminiService;
import com.savvio.savvio.service.GmailMailReader;
import com.savvio.savvio.service.GoogleTokenVerifierService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@RestController
@RequestMapping("/test")
@RequiredArgsConstructor
public class TestController {
    private final GeminiService geminiService;
    private final GoogleTokenVerifierService googleTokenVerifierService;
    private final GmailMailReader gmailMailReader;
    private final GoogleAccessRepository googleAccessRepository;
    private final com.savvio.savvio.service.GoogleTokenRefreshService googleTokenRefreshService;

    @GetMapping("/gmail/debug/{userId}")
    public ResponseEntity<?> debugGoogleAccess(@PathVariable Long userId) {
        Optional<GoogleAccess> accessOpt = googleAccessRepository.findByUserId(userId);

        if (accessOpt.isEmpty()) {
            return ResponseEntity.ok(Map.of(
                    "found", false,
                    "message", "No GoogleAccess record for userId: " + userId));
        }

        GoogleAccess access = accessOpt.get();

        boolean refreshTokenLooksLikeAuthCode = access.getRefreshToken() != null &&
                access.getRefreshToken().startsWith("4/");

        java.util.HashMap<String, Object> result = new java.util.HashMap<>();
        result.put("found", true);
        result.put("userId", userId);
        result.put("googleId", access.getGoogleId() != null ? access.getGoogleId() : "null");
        result.put("hasAccessToken", access.getAccessToken() != null && !access.getAccessToken().isEmpty());
        result.put("accessTokenPreview",
                access.getAccessToken() != null
                        ? access.getAccessToken().substring(0, Math.min(20, access.getAccessToken().length())) + "..."
                        : "null");
        result.put("hasRefreshToken", access.getRefreshToken() != null && !access.getRefreshToken().isEmpty());
        result.put("refreshTokenPreview",
                access.getRefreshToken() != null
                        ? access.getRefreshToken().substring(0, Math.min(20, access.getRefreshToken().length())) + "..."
                        : "null");
        result.put("refreshTokenLooksLikeAuthCode", refreshTokenLooksLikeAuthCode);
        result.put("tokenExpiry", access.getTokenExpiry() != null ? access.getTokenExpiry().toString() : "null");
        result.put("isTokenExpired", access.isTokenExpired());
        result.put("gmailAccessGranted", access.isGmailAccessGranted());

        return ResponseEntity.ok(result);
    }

    @PostMapping("/gmail/refresh-token/{userId}")
    public ResponseEntity<?> forceRefreshToken(@PathVariable Long userId) {
        try {
            Optional<GoogleAccess> accessOpt = googleAccessRepository.findByUserId(userId);

            if (accessOpt.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of(
                        "success", false,
                        "error", "No GoogleAccess record for userId: " + userId));
            }

            GoogleAccess access = accessOpt.get();
            String newAccessToken = googleTokenRefreshService.getValidAccessToken(access);

            access = googleAccessRepository.findByUserId(userId).orElse(access);

            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Token refreshed successfully",
                    "newAccessTokenPreview", newAccessToken.substring(0, Math.min(20, newAccessToken.length())) + "...",
                    "newTokenExpiry", access.getTokenExpiry() != null ? access.getTokenExpiry().toString() : "null",
                    "hasNewRefreshToken",
                    access.getRefreshToken() != null && !access.getRefreshToken().startsWith("4/")));
        } catch (Exception e) {
            log.error("Failed to refresh token for userId {}: {}", userId, e.getMessage(), e);
            return ResponseEntity.status(500).body(Map.of(
                    "success", false,
                    "error", e.getMessage()));
        }
    }

    @GetMapping("/gmail/validate-token/{userId}")
    public ResponseEntity<?> validateToken(@PathVariable Long userId) {
        try {
            Optional<GoogleAccess> accessOpt = googleAccessRepository.findByUserId(userId);

            if (accessOpt.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of(
                        "success", false,
                        "error", "No GoogleAccess record for userId: " + userId));
            }

            GoogleAccess access = accessOpt.get();
            String accessToken = access.getAccessToken();

            if (accessToken == null || accessToken.isEmpty()) {
                return ResponseEntity.ok(Map.of(
                        "success", false,
                        "error", "No access token available"));
            }

            String tokenInfoUrl = "https://oauth2.googleapis.com/tokeninfo?access_token=" + accessToken;

            java.net.http.HttpClient client = java.net.http.HttpClient.newHttpClient();
            java.net.http.HttpRequest request = java.net.http.HttpRequest.newBuilder()
                    .uri(java.net.URI.create(tokenInfoUrl))
                    .GET()
                    .build();

            java.net.http.HttpResponse<String> response = client.send(request,
                    java.net.http.HttpResponse.BodyHandlers.ofString());

            java.util.HashMap<String, Object> result = new java.util.HashMap<>();
            result.put("statusCode", response.statusCode());
            result.put("tokenInfoResponse", response.body());
            result.put("isValid", response.statusCode() == 200);

            return ResponseEntity.ok(result);

        } catch (Exception e) {
            log.error("Failed to validate token for userId {}: {}", userId, e.getMessage(), e);
            return ResponseEntity.status(500).body(Map.of(
                    "success", false,
                    "error", e.getMessage()));
        }
    }

    @PostMapping("/gmail/set-token/{userId}")
    public ResponseEntity<?> setAccessToken(@PathVariable Long userId, @RequestBody Map<String, String> body) {
        try {
            String accessToken = body.get("accessToken");
            if (accessToken == null || accessToken.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of(
                        "success", false,
                        "error", "accessToken is required"));
            }

            Optional<GoogleAccess> accessOpt = googleAccessRepository.findByUserId(userId);
            if (accessOpt.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of(
                        "success", false,
                        "error", "No GoogleAccess record for userId: " + userId));
            }

            GoogleAccess access = accessOpt.get();
            access.setAccessToken(accessToken);
            access.setTokenExpiry(java.time.Instant.now().plusSeconds(3600));
            googleAccessRepository.save(access);

            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Access token updated for userId: " + userId));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of(
                    "success", false,
                    "error", e.getMessage()));
        }
    }

    @GetMapping("/ai-structured")
    public ResponseEntity<GeminiReceiptResponseDTO> testAiStructured() {
        try {
            byte[] imageBytes = loadTestImage();
            return ResponseEntity.ok(geminiService.analyzeReceiptStructured(imageBytes, "image/png"));
        } catch (Exception e) {
            throw new RuntimeException("Błąd podczas przetwarzania testowego obrazu", e);
        }
    }

    private byte[] loadTestImage() throws java.io.IOException {
        java.nio.file.Path imagePath = java.nio.file.Paths.get("src/main/resources/static/test.png");
        return java.nio.file.Files.readAllBytes(imagePath);
    }

    @PostMapping("/verify-google-token")
    public ResponseEntity<Map<String, Object>> testGoogleToken(@RequestBody Map<String, String> payload) {
        try {
            String idToken = payload.get("idToken");
            if (idToken == null || idToken.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "idToken is required"));
            }

            com.google.api.client.googleapis.auth.oauth2.GoogleIdToken.Payload tokenPayload = googleTokenVerifierService
                    .verifyIdToken(idToken);

            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "googleId", tokenPayload.getSubject(),
                    "email", tokenPayload.getEmail(),
                    "emailVerified", tokenPayload.getEmailVerified(),
                    "name", tokenPayload.get("name") != null ? tokenPayload.get("name") : "N/A",
                    "givenName", tokenPayload.get("given_name") != null ? tokenPayload.get("given_name") : "N/A",
                    "familyName", tokenPayload.get("family_name") != null ? tokenPayload.get("family_name") : "N/A",
                    "picture", tokenPayload.get("picture") != null ? tokenPayload.get("picture") : "N/A"));
        } catch (Exception e) {
            return ResponseEntity.status(401).body(Map.of(
                    "success", false,
                    "error", "Invalid Google ID token: " + e.getMessage()));
        }
    }

    @GetMapping("/google-signin-status")
    public ResponseEntity<Map<String, String>> googleSignInStatus() {
        try {
            return ResponseEntity.ok(Map.of(
                    "status", "Google Sign-In is configured",
                    "message", "Using Google API Client for token verification",
                    "verifier", "GoogleIdTokenVerifier"));
        } catch (Exception e) {
            return ResponseEntity.ok(Map.of(
                    "status", "error",
                    "message", e.getMessage()));
        }
    }

    @GetMapping("/gmail/purchases")
    public ResponseEntity<?> getTestPurchaseEmails(
            @RequestParam(required = false, defaultValue = "20") Integer maxResults) {
        Long testUserId = 7L;
        log.info("Fetching purchase emails for test user: {}", testUserId);

        try {
            List<GeminiEmailResponseDTO> emails = gmailMailReader.getPurchaseEmails(testUserId, maxResults);

            return ResponseEntity.ok(emails);
        } catch (IllegalArgumentException e) {
            log.warn("User {} has no Gmail access: {}", testUserId, e.getMessage());
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "error", e.getMessage()));
        } catch (Exception e) {
            log.error("Error fetching purchase emails: {}", e.getMessage(), e);
            return ResponseEntity.status(500).body(Map.of(
                    "success", false,
                    "error", "Failed to fetch emails: " + e.getMessage()));
        }
    }

    @GetMapping("/gmail/purchases/{userId}")
    public ResponseEntity<?> getPurchaseEmailsForUser(
            @PathVariable Long userId,
            @RequestParam(required = false, defaultValue = "20") Integer maxResults) {
        log.info("Fetching purchase emails for user: {}", userId);

        try {
            List<GeminiEmailResponseDTO> emails = gmailMailReader.getPurchaseEmails(userId, maxResults);

            return ResponseEntity.ok(emails);
        } catch (IllegalArgumentException e) {
            log.warn("User {} has no Gmail access: {}", userId, e.getMessage());
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "error", e.getMessage()));
        } catch (Exception e) {
            log.error("Error fetching purchase emails: {}", e.getMessage(), e);
            return ResponseEntity.status(500).body(Map.of(
                    "success", false,
                    "error", "Failed to fetch emails: " + e.getMessage()));
        }
    }
}

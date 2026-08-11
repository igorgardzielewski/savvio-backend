package com.savvio.savvio.service;

import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeTokenRequest;
import com.google.api.client.googleapis.auth.oauth2.GoogleRefreshTokenRequest;
import com.google.api.client.googleapis.auth.oauth2.GoogleTokenResponse;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.savvio.savvio.model.GoogleAccess;
import com.savvio.savvio.repository.GoogleAccessRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Instant;

@Slf4j
@Service
@RequiredArgsConstructor
public class GoogleTokenRefreshService {

    @Value("${google.client-id}")
    private String clientId;

    @Value("${google.client-secret}")
    private String clientSecret;

    private final GoogleAccessRepository googleAccessRepository;

    public GoogleTokenResponse exchangeAuthCodeForTokens(String authCode) throws IOException {
        log.info("Exchanging auth code for tokens...");

        GoogleTokenResponse response = new GoogleAuthorizationCodeTokenRequest(
                new NetHttpTransport(),
                GsonFactory.getDefaultInstance(),
                "https://oauth2.googleapis.com/token",
                clientId,
                clientSecret,
                authCode,
                "").execute();

        log.info("Auth code exchanged successfully. Has refresh token: {}",
                response.getRefreshToken() != null);

        return response;
    }

    public String getValidAccessToken(GoogleAccess googleAccess) throws IOException {
        if (googleAccess == null) {
            throw new IllegalArgumentException("Google access is null");
        }

        log.info(
                "GoogleAccess state - userId: {}, hasAccessToken: {}, hasRefreshToken: {}, tokenExpiry: {}, gmailGranted: {}",
                googleAccess.getUser() != null ? googleAccess.getUser().getId() : "null",
                googleAccess.getAccessToken() != null && !googleAccess.getAccessToken().isEmpty(),
                googleAccess.getRefreshToken() != null && !googleAccess.getRefreshToken().isEmpty(),
                googleAccess.getTokenExpiry(),
                googleAccess.isGmailAccessGranted());

        boolean hasRealRefreshToken = googleAccess.getRefreshToken() != null &&
                googleAccess.getRefreshToken().startsWith("1/");

        boolean hasAuthCode = googleAccess.getRefreshToken() != null &&
                googleAccess.getRefreshToken().startsWith("4/");

        if (hasRealRefreshToken) {
            log.info("Have real refresh token, attempting refresh...");
            return refreshAccessToken(googleAccess);
        }

        if (hasAuthCode) {
            log.info("RefreshToken looks like an authorization code, attempting exchange...");
            try {
                return exchangeAuthCodeAndUpdate(googleAccess);
            } catch (IOException e) {
                log.warn("Failed to exchange auth code (probably already used): {}", e.getMessage());

                if (googleAccess.getAccessToken() != null && !googleAccess.getAccessToken().isEmpty()) {
                    log.info("Auth code exchange failed, but we have an accessToken - trying to use it directly");
                    return googleAccess.getAccessToken();
                }
                throw new IOException("Authorization code is invalid/expired. User needs to sign in again with Google.",
                        e);
            }
        }

        if (googleAccess.getAccessToken() != null && !googleAccess.getAccessToken().isEmpty()) {
            log.info("No valid refresh mechanism, using existing accessToken");
            return googleAccess.getAccessToken();
        }

        throw new IllegalArgumentException("No valid tokens available - user needs to re-authenticate with Google");
    }

    private String exchangeAuthCodeAndUpdate(GoogleAccess googleAccess) throws IOException {
        try {
            GoogleTokenResponse response = exchangeAuthCodeForTokens(googleAccess.getRefreshToken());

            googleAccess.setAccessToken(response.getAccessToken());
            if (response.getRefreshToken() != null) {
                googleAccess.setRefreshToken(response.getRefreshToken());
            }
            googleAccess.setTokenExpiry(Instant.now().plusSeconds(
                    response.getExpiresInSeconds() != null ? response.getExpiresInSeconds() : 3600));
            googleAccessRepository.save(googleAccess);

            log.info("Auth code exchanged and tokens saved. New refresh token: {}",
                    response.getRefreshToken() != null);
            return response.getAccessToken();
        } catch (IOException e) {
            log.error("Failed to exchange auth code: {}", e.getMessage());
            throw new IOException("Failed to exchange authorization code: " + e.getMessage(), e);
        }
    }

    private String refreshAccessToken(GoogleAccess googleAccess) throws IOException {
        log.debug("Using clientId: {}, clientSecret length: {}", clientId,
                clientSecret != null ? clientSecret.length() : 0);

        try {
            GoogleTokenResponse response = new GoogleRefreshTokenRequest(
                    new NetHttpTransport(),
                    GsonFactory.getDefaultInstance(),
                    googleAccess.getRefreshToken(),
                    clientId,
                    clientSecret).execute();

            googleAccess.setAccessToken(response.getAccessToken());
            googleAccess.setTokenExpiry(Instant.now().plusSeconds(response.getExpiresInSeconds()));
            googleAccessRepository.save(googleAccess);

            log.info("Access token refreshed successfully, expires in {} seconds", response.getExpiresInSeconds());
            return response.getAccessToken();
        } catch (IOException e) {
            log.error("Failed to refresh token: {}", e.getMessage());
            throw new IOException("Failed to refresh Google access token: " + e.getMessage(), e);
        }
    }
}

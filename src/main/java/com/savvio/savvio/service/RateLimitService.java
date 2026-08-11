package com.savvio.savvio.service;

import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RateLimitService {

    private final ConcurrentHashMap<String, LocalDateTime> requestTimestamps = new ConcurrentHashMap<>();
    private static final int COOLDOWN_MINUTES = 5;

    public void recordRequest(String email) {
        requestTimestamps.put(email, LocalDateTime.now());
    }

    public boolean canRequest(String email) {
        LocalDateTime lastRequest = requestTimestamps.get(email);

        if (lastRequest == null) {
            return true;
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime allowedAfter = lastRequest.plusMinutes(COOLDOWN_MINUTES);

        if (now.isAfter(allowedAfter)) {
            requestTimestamps.remove(email);
            return true;
        }

        return false;
    }

    public long getRemainingCooldownSeconds(String email) {
        LocalDateTime lastRequest = requestTimestamps.get(email);

        if (lastRequest == null) {
            return 0;
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime allowedAfter = lastRequest.plusMinutes(COOLDOWN_MINUTES);

        if (now.isAfter(allowedAfter)) {
            requestTimestamps.remove(email);
            return 0;
        }

        return java.time.Duration.between(now, allowedAfter).getSeconds();
    }
}

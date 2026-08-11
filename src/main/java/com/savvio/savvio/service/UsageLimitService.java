package com.savvio.savvio.service;

import com.savvio.savvio.model.SavvioUser;
import com.savvio.savvio.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class UsageLimitService {

    private final UserRepository userRepository;

    private static final int FREE_DAILY_CHAT_LIMIT = 5;
    private static final int FREE_DAILY_OCR_LIMIT = 2;

    @Transactional
    public void resetDailyUsageIfNeeded(SavvioUser user) {
        LocalDate today = LocalDate.now();
        if (user.getLastUsageReset() == null || !user.getLastUsageReset().equals(today)) {
            user.setDailyChatCount(0);
            user.setDailyOcrCount(0);
            user.setLastUsageReset(today);
            userRepository.save(user);
        }
    }

    public boolean canUseChat(SavvioUser user) {
        if (user.isPremium()) {
            return true;
        }
        resetDailyUsageIfNeeded(user);
        return user.getDailyChatCount() < FREE_DAILY_CHAT_LIMIT;
    }

    public boolean canUseOcr(SavvioUser user) {
        if (user.isPremium()) {
            return true;
        }
        resetDailyUsageIfNeeded(user);
        return user.getDailyOcrCount() < FREE_DAILY_OCR_LIMIT;
    }

    @Transactional
    public void incrementChatUsage(SavvioUser user) {
        if (!user.isPremium()) {
            user.setDailyChatCount(user.getDailyChatCount() + 1);
            userRepository.save(user);
        }
    }

    @Transactional
    public void incrementOcrUsage(SavvioUser user) {
        if (!user.isPremium()) {
            user.setDailyOcrCount(user.getDailyOcrCount() + 1);
            userRepository.save(user);
        }
    }

    public int getDailyChatLimit(SavvioUser user) {
        return user.isPremium() ? -1 : FREE_DAILY_CHAT_LIMIT;
    }

    public int getDailyOcrLimit(SavvioUser user) {
        return user.isPremium() ? -1 : FREE_DAILY_OCR_LIMIT;
    }
}

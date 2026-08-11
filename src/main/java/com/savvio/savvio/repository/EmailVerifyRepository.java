package com.savvio.savvio.repository;

import com.savvio.savvio.model.EmailVerify;
import com.savvio.savvio.model.SavvioUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface EmailVerifyRepository extends JpaRepository<EmailVerify, Long> {
    Optional<EmailVerify> findByUserAndVerificationCodeAndVerifiedFalseAndExpiresAtAfter(
            SavvioUser user,
            String verificationCode,
            LocalDateTime now
    );

    Optional<EmailVerify> findTopByUserOrderByCreatedAtDesc(SavvioUser user);

    void deleteByExpiresAtBefore(LocalDateTime now);
}


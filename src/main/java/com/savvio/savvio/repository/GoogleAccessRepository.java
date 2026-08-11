package com.savvio.savvio.repository;

import com.savvio.savvio.model.GoogleAccess;
import com.savvio.savvio.model.SavvioUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface GoogleAccessRepository extends JpaRepository<GoogleAccess, Long> {
    Optional<GoogleAccess> findByUser(SavvioUser user);
    Optional<GoogleAccess> findByGoogleId(String googleId);
    Optional<GoogleAccess> findByUserId(Long userId);
}


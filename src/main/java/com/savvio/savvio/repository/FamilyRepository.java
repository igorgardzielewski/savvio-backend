package com.savvio.savvio.repository;

import com.savvio.savvio.model.Family;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FamilyRepository extends JpaRepository<Family, Long> {
    Optional<Family> findByOwnerId(Long ownerId);

    Optional<Family> findByInviteCode(String inviteCode);
}

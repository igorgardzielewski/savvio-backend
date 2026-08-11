package com.savvio.savvio.repository;

import com.savvio.savvio.model.FamilyMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FamilyMemberRepository extends JpaRepository<FamilyMember, Long> {
    List<FamilyMember> findByFamilyId(Long familyId);

    Optional<FamilyMember> findByUserId(Long userId);

    int countByFamilyId(Long familyId);

    boolean existsByUserId(Long userId);
}

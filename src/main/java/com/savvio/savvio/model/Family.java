package com.savvio.savvio.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Family {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true)
    private String inviteCode;
    private LocalDateTime inviteCodeExpiresAt;

    @ManyToOne
    @JoinColumn(name = "owner_id")
    private SavvioUser owner;

    @OneToMany(mappedBy = "family")
    private List<FamilyMember> members;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
        if (inviteCode == null) {
            inviteCode = generateInviteCode();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    private String generateInviteCode() {
        return java.util.UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }
}
package com.savvio.savvio.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SavvioUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String firstName;
    private String lastName;

    private String email;
    private String password;
    private String googleId;
    private String avatarUrl;
    private LocalDate dateOfBirth;
    @Builder.Default
    private boolean aiTutorialWatched = false;
    @Builder.Default
    private boolean active = true;

    @Builder.Default
    private boolean emailVerified = false;

    private String stripeCustomerId;
    @Builder.Default
    private boolean premium = false;
    private LocalDateTime premiumUntil;
    @Builder.Default
    private int dailyChatCount = 0;
    @Builder.Default
    private int dailyOcrCount = 0;
    private LocalDate lastUsageReset;

    @ManyToOne
    @JoinColumn(name = "current_budget_id", foreignKey = @ForeignKey(name = "fk_current_budget", foreignKeyDefinition = "FOREIGN KEY (current_budget_id) REFERENCES budget(id) ON DELETE SET NULL"))
    private Budget currentBudget;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Budget> allBudgets;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Subscription> subscriptions;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Goal> goals;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

}
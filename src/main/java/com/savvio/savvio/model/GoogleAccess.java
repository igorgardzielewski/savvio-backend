package com.savvio.savvio.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GoogleAccess {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "user_id")
    private SavvioUser user;

    private String googleId;

    @Column(length = 2048)
    private String accessToken;

    @Column(length = 512)
    private String refreshToken;

    private Instant tokenExpiry;

    private boolean gmailAccessGranted;

    public boolean isTokenExpired() {
        return tokenExpiry != null && Instant.now().isAfter(tokenExpiry);
    }
}


package com.savvio.savvio.controller;

import com.savvio.savvio.dto.SubscriptionAddDTO;
import com.savvio.savvio.dto.SubscriptionResponseDTO;
import com.savvio.savvio.model.SavvioUser;
import com.savvio.savvio.service.SubscriptionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/subscriptions")
@RequiredArgsConstructor
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    @PostMapping("/add")
    public ResponseEntity<SubscriptionResponseDTO> addSubscription(
            @AuthenticationPrincipal SavvioUser user,
            @RequestBody SubscriptionAddDTO dto) {
        return ResponseEntity.ok(subscriptionService.addSubscription(user, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteSubscription(
            @AuthenticationPrincipal SavvioUser user,
            @PathVariable Long id) {
        subscriptionService.deleteSubscription(user, id);
        return ResponseEntity.ok().build();
    }
}

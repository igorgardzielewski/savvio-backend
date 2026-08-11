package com.savvio.savvio.controller;

import com.savvio.savvio.dto.CheckoutSessionResponseDTO;
import com.savvio.savvio.dto.MessageDTO;
import com.savvio.savvio.exception.BadRequestException;
import com.savvio.savvio.model.SavvioUser;
import com.savvio.savvio.repository.UserRepository;
import com.savvio.savvio.service.StripeService;
import com.stripe.exception.StripeException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/stripe")
@RequiredArgsConstructor
@Slf4j
public class StripeController {

    private final StripeService stripeService;
    private final UserRepository userRepository;

    @PostMapping("/create-checkout-session")
    public ResponseEntity<CheckoutSessionResponseDTO> createCheckoutSession(
            @AuthenticationPrincipal SavvioUser user,
            @RequestParam("price_id") String priceId) {
        try {
            SavvioUser managedUser = userRepository.findById(user.getId())
                    .orElseThrow(() -> new BadRequestException("user", "User not found"));

            String url = stripeService.createCheckoutSession(managedUser, priceId);
            return ResponseEntity.ok(CheckoutSessionResponseDTO.builder().url(url).build());
        } catch (StripeException e) {
            log.error("Stripe checkout session creation failed: {}", e.getMessage());
            throw new BadRequestException("stripe", e.getMessage());
        }
    }

    @PostMapping("/create-portal-session")
    public ResponseEntity<CheckoutSessionResponseDTO> createPortalSession(
            @AuthenticationPrincipal SavvioUser user) {
        try {
            SavvioUser managedUser = userRepository.findById(user.getId())
                    .orElseThrow(() -> new BadRequestException("user", "User not found"));

            if (managedUser.getStripeCustomerId() == null) {
                throw new BadRequestException("stripe", "No Stripe customer found");
            }

            String url = stripeService.createPortalSession(managedUser.getStripeCustomerId());
            return ResponseEntity.ok(CheckoutSessionResponseDTO.builder().url(url).build());
        } catch (StripeException e) {
            log.error("Stripe portal session creation failed: {}", e.getMessage());
            throw new BadRequestException("stripe", e.getMessage());
        }
    }

    @PostMapping("/webhook")
    public ResponseEntity<MessageDTO> handleWebhook(
            @RequestBody String payload,
            @RequestHeader("Stripe-Signature") String sigHeader) {
        stripeService.handleWebhook(payload, sigHeader);
        return ResponseEntity.ok(MessageDTO.builder().message("Success").build());
    }

    @GetMapping("/success")
    public ResponseEntity<MessageDTO> success(@RequestParam("session_id") String sessionId) {
        return ResponseEntity.ok(MessageDTO.builder()
                .message("Payment successful! You are now a premium member.")
                .build());
    }

    @GetMapping("/cancel")
    public ResponseEntity<MessageDTO> cancel() {
        return ResponseEntity.ok(MessageDTO.builder()
                .message("Payment cancelled.")
                .build());
    }

    @GetMapping("/subscription")
    public ResponseEntity<com.savvio.savvio.dto.SubscriptionDetailsDTO> getSubscription(
            @AuthenticationPrincipal SavvioUser user) {
        try {
            SavvioUser managedUser = userRepository.findById(user.getId())
                    .orElseThrow(() -> new BadRequestException("user", "User not found"));

            if (managedUser.getStripeCustomerId() == null) {
                return ResponseEntity.ok(null);
            }

            var details = stripeService.getSubscriptionDetails(managedUser.getStripeCustomerId());
            return ResponseEntity.ok(details);
        } catch (StripeException e) {
            log.error("Failed to get subscription details: {}", e.getMessage());
            throw new BadRequestException("stripe", e.getMessage());
        }
    }
}

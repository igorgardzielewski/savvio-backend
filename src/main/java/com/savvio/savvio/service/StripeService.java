package com.savvio.savvio.service;

import com.savvio.savvio.model.SavvioUser;
import com.savvio.savvio.repository.UserRepository;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Event;
import com.stripe.model.EventDataObjectDeserializer;
import com.stripe.model.Subscription;
import com.stripe.model.StripeObject;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import com.stripe.param.checkout.SessionCreateParams;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Service
@RequiredArgsConstructor
@Slf4j
public class StripeService {

    private final UserRepository userRepository;

    @Value("${stripe.webhook.secret}")
    private String webhookSecret;

    @Value("${stripe.domain}")
    private String domain;

    public String createCheckoutSession(SavvioUser user, String priceId) throws StripeException {
        SessionCreateParams.Builder paramsBuilder = SessionCreateParams.builder()
                .addLineItem(SessionCreateParams.LineItem.builder()
                        .setPrice(priceId)
                        .setQuantity(1L)
                        .build())
                .setMode(SessionCreateParams.Mode.SUBSCRIPTION)
                .setSuccessUrl("exp://192.168.100.55:8081/--/(profile)?payment=success")
                .setCancelUrl("exp://192.168.100.55:8081/--/(profile)?payment=cancel")
                .setClientReferenceId(user.getId().toString());

        if (user.getStripeCustomerId() != null) {
            paramsBuilder.setCustomer(user.getStripeCustomerId());
        } else {
            paramsBuilder.setCustomerEmail(user.getEmail());
        }

        Session session = Session.create(paramsBuilder.build());
        return session.getUrl();
    }

    public String createPortalSession(String customerId) throws StripeException {
        com.stripe.param.billingportal.SessionCreateParams params = com.stripe.param.billingportal.SessionCreateParams
                .builder()
                .setCustomer(customerId)
                .setReturnUrl("exp://192.168.100.55:8081/--/(profile)")
                .build();

        com.stripe.model.billingportal.Session portalSession = com.stripe.model.billingportal.Session.create(params);

        return portalSession.getUrl();
    }

    public com.savvio.savvio.dto.SubscriptionDetailsDTO getSubscriptionDetails(String customerId)
            throws StripeException {
        com.stripe.param.SubscriptionListParams params = com.stripe.param.SubscriptionListParams.builder()
                .setCustomer(customerId)
                .setStatus(com.stripe.param.SubscriptionListParams.Status.ACTIVE)
                .setLimit(1L)
                .build();

        com.stripe.model.SubscriptionCollection subscriptions = Subscription.list(params);

        if (subscriptions.getData().isEmpty()) {
            return null;
        }

        Subscription subscription = subscriptions.getData().get(0);
        com.stripe.model.SubscriptionItem item = subscription.getItems().getData().get(0);
        com.stripe.model.Price price = item.getPrice();

        String planName = price.getProduct() != null ? com.stripe.model.Product.retrieve(price.getProduct()).getName()
                : "Premium";

        return com.savvio.savvio.dto.SubscriptionDetailsDTO.builder()
                .status(subscription.getStatus())
                .currentPeriodEnd(LocalDateTime.ofInstant(
                        Instant.ofEpochSecond(subscription.getCurrentPeriodEnd()),
                        ZoneId.systemDefault()))
                .cancelAtPeriodEnd(subscription.getCancelAtPeriodEnd())
                .planName(planName)
                .planPrice(price.getUnitAmount() != null ? price.getUnitAmount() / 100.0 : null)
                .planInterval(price.getRecurring() != null ? price.getRecurring().getInterval() : null)
                .build();
    }

    @Transactional
    public void handleWebhook(String payload, String sigHeader) {
        Event event;
        try {
            event = Webhook.constructEvent(payload, sigHeader, webhookSecret);
        } catch (SignatureVerificationException e) {
            log.error("Webhook signature verification failed: {}", e.getMessage());
            throw new RuntimeException("Invalid signature");
        }

        EventDataObjectDeserializer dataObjectDeserializer = event.getDataObjectDeserializer();
        StripeObject stripeObject;

        if (dataObjectDeserializer.getObject().isPresent()) {
            stripeObject = dataObjectDeserializer.getObject().get();
        } else {
            try {
                stripeObject = dataObjectDeserializer.deserializeUnsafe();
            } catch (Exception e) {
                log.error("deserialization failed", e.getMessage());
                return;
            }
        }

        if (stripeObject == null) {
            log.warn("stripeObject is null for event type: {}", event.getType());
            return;
        }

        switch (event.getType()) {
            case "checkout.session.completed" -> handleCheckoutCompleted((Session) stripeObject);
            case "customer.subscription.created", "customer.subscription.updated" ->
                handleSubscriptionUpdate((Subscription) stripeObject);
            case "customer.subscription.deleted" -> handleSubscriptionDeleted((Subscription) stripeObject);
            default -> {
            }
        }
    }

    private void handleCheckoutCompleted(Session session) {
        String clientReferenceId = session.getClientReferenceId();
        String customerId = session.getCustomer();
        String subscriptionId = session.getSubscription();

        if (clientReferenceId != null) {
            Long userId = Long.parseLong(clientReferenceId);
            userRepository.findById(userId).ifPresent(user -> {
                user.setStripeCustomerId(customerId);
                user.setPremium(true);

                if (subscriptionId != null) {
                    try {
                        Subscription subscription = Subscription.retrieve(subscriptionId);
                        if (subscription.getCurrentPeriodEnd() != null) {
                            LocalDateTime premiumUntil = LocalDateTime.ofInstant(
                                    Instant.ofEpochSecond(subscription.getCurrentPeriodEnd()),
                                    ZoneId.systemDefault());
                            user.setPremiumUntil(premiumUntil);
                        }
                    } catch (StripeException e) {
                        log.warn("subscription retrieval failed for subscriptionId: {}", subscriptionId,
                                e.getMessage());
                    }
                }

                userRepository.save(user);
            });
        }
    }

    private void handleSubscriptionUpdate(Subscription subscription) {
        String customerId = subscription.getCustomer();
        String status = subscription.getStatus();

        userRepository.findByStripeCustomerId(customerId).ifPresent(user -> {
            boolean isPremium = "active".equals(status) || "trialing".equals(status);
            user.setPremium(isPremium);

            if (isPremium && subscription.getCurrentPeriodEnd() != null) {
                LocalDateTime premiumUntil = LocalDateTime.ofInstant(
                        Instant.ofEpochSecond(subscription.getCurrentPeriodEnd()),
                        ZoneId.systemDefault());
                user.setPremiumUntil(premiumUntil);
            }

            userRepository.save(user);
        });
    }

    private void handleSubscriptionDeleted(Subscription subscription) {
        String customerId = subscription.getCustomer();

        userRepository.findByStripeCustomerId(customerId).ifPresent(user -> {
            user.setPremium(false);
            user.setPremiumUntil(null);
            userRepository.save(user);
        });
    }
}

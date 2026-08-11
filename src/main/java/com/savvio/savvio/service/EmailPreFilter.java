package com.savvio.savvio.service;

import com.savvio.savvio.dto.NormalizedEmail;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

@Slf4j
@Service
public class EmailPreFilter {

    private static final List<String> TRUSTED_DOMAINS = Arrays.asList(
            "paypal.com", "stripe.com", "square.com",
            "youtube.com",
            "apple.com", "google.com", "microsoft.com",
            "netflix.com", "spotify.com", "amazon.com",
            "allegro.pl", "olx.pl", "empik.com",
            "play.pl", "orange.pl", "plus.pl", "t-mobile.pl");

    private static final List<String> TRANSACTION_KEYWORDS = Arrays.asList(

            "paragon", "faktura", "płatność", "zapłacono", "transakcja",
            "potwierdzenie zamówienia", "potwierdzenie płatności", "rachunek",
            "invoice", "payment", "paid", "transaction", "order confirmation",

            "receipt", "your order", "purchase confirmation", "payment received",
            "subscription renewed", "subscription receipt", "order receipt",
            "thank you for your purchase", "thank you for your order");

    private static final List<String> MARKETING_KEYWORDS = Arrays.asList(

            "oferta", "promocja", "zniżka", "rabat", "wyprzedaż",
            "ostatnia szansa", "nie przegap", "sprawdź", "zobacz",
            "kup teraz", "zamów teraz", "darmowa dostawa",
            "newsletter", "wypisz się", "kliknij tutaj",

            "sale", "discount", "offer", "promo", "deal",
            "limited time", "don't miss", "shop now", "buy now",
            "free shipping", "unsubscribe", "click here",
            "save now", "exclusive offer", "special offer");

    private static final Pattern AMOUNT_PATTERN = Pattern.compile(
            "(?:PLN|zł|USD|EUR|GBP|\\$|€|£)\\s*\\d+[.,]\\d{2}|\\d+[.,]\\d{2}\\s*(?:PLN|zł|USD|EUR|GBP)",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern ORDER_NUMBER_PATTERN = Pattern.compile(
            "(?:order|zamówienie|transaction|invoice|faktura)\\s*(?:number|nr|#|no\\.?)\\s*[A-Z0-9-]{5,}",
            Pattern.CASE_INSENSITIVE);

    public boolean shouldProcessWithAI(NormalizedEmail email) {
        if (email == null || email.getBody() == null) {
            return false;
        }

        String subject = (email.getSubject() != null ? email.getSubject() : "").toLowerCase();
        String from = (email.getFrom() != null ? email.getFrom() : "").toLowerCase();
        String body = email.getBody().toLowerCase();

        if (isFromTrustedDomain(from)) {
            log.debug("Email from trusted domain: {}", from);
            return true;
        }

        if (hasMarketingKeywords(subject, body)) {
            log.debug("Rejected: marketing keywords detected in subject/body");
            return false;
        }

        boolean hasTransactionKeyword = hasTransactionKeywords(subject, body);
        if (!hasTransactionKeyword) {
            log.debug("Rejected: no transaction keywords found");
            return false;
        }

        int confidence = calculateConfidenceScore(subject, body);

        if (confidence < 3) {
            log.debug("Rejected: low confidence score ({})", confidence);
            return false;
        }

        log.debug("Passed pre-filter with confidence score: {}", confidence);
        return true;
    }

    private int calculateConfidenceScore(String subject, String body) {
        int score = 0;

        if (AMOUNT_PATTERN.matcher(subject).find()) {
            score += 2;
        }

        if (AMOUNT_PATTERN.matcher(body).find()) {
            score += 1;
        }

        if (ORDER_NUMBER_PATTERN.matcher(body).find()) {
            score += 2;
        }

        if (TRANSACTION_KEYWORDS.stream().anyMatch(subject::contains)) {
            score += 1;
        }

        if (!body.contains("unsubscribe") && !body.contains("wypisz się")) {
            score += 1;
        }

        if (body.contains("view in browser") || body.contains("zobacz w przeglądarce")) {
            score -= 2;
        }

        return score;
    }

    private boolean isFromTrustedDomain(String from) {
        return TRUSTED_DOMAINS.stream()
                .anyMatch(domain -> from.contains(domain));
    }

    private boolean hasMarketingKeywords(String subject, String body) {

        long keywordsInSubject = MARKETING_KEYWORDS.stream()
                .filter(subject::contains)
                .count();

        if (keywordsInSubject > 0) {
            return true;
        }

        long keywordsInBody = MARKETING_KEYWORDS.stream()
                .filter(body::contains)
                .count();

        return keywordsInBody >= 2;
    }

    private boolean hasTransactionKeywords(String subject, String body) {
        return TRANSACTION_KEYWORDS.stream()
                .anyMatch(keyword -> subject.contains(keyword) || body.contains(keyword));
    }

    public FilterDecision analyzeEmail(NormalizedEmail email) {
        String subject = (email.getSubject() != null ? email.getSubject() : "").toLowerCase();
        String from = (email.getFrom() != null ? email.getFrom() : "").toLowerCase();
        String body = email.getBody().toLowerCase();

        FilterDecision decision = new FilterDecision();
        decision.shouldProcess = true;
        decision.reasons = new java.util.ArrayList<>();

        if (isFromTrustedDomain(from)) {
            decision.reasons.add("Trusted domain");
            return decision;
        }

        if (hasMarketingKeywords(subject, body)) {
            decision.shouldProcess = false;
            decision.reasons.add("Marketing keywords detected");
            return decision;
        }

        if (!hasTransactionKeywords(subject, body)) {
            decision.shouldProcess = false;
            decision.reasons.add("No transaction keywords");
            return decision;
        }

        int score = calculateConfidenceScore(subject, body);
        decision.confidenceScore = score;
        decision.reasons.add("Confidence score: " + score);

        if (score < 3) {
            decision.shouldProcess = false;
            decision.reasons.add("Score too low");
        }

        return decision;
    }

    public static class FilterDecision {
        public boolean shouldProcess;
        public int confidenceScore;
        public List<String> reasons;
    }
}
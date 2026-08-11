package com.savvio.savvio.service;

import com.google.api.client.googleapis.auth.oauth2.GoogleCredential;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.gmail.Gmail;
import com.google.api.services.gmail.model.ListMessagesResponse;
import com.google.api.services.gmail.model.Message;
import com.savvio.savvio.dto.GeminiEmailResponseDTO;
import com.savvio.savvio.dto.NormalizedEmail;
import com.savvio.savvio.model.GoogleAccess;
import com.savvio.savvio.repository.GoogleAccessRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static java.lang.Double.parseDouble;
import static java.lang.Integer.parseInt;

@Slf4j
@Service
@RequiredArgsConstructor
public class GmailMailReader {

    private final GoogleAccessRepository googleAccessRepository;
    private final GoogleTokenRefreshService tokenRefreshService;
    private final GeminiService geminiService;
    private final EmailNormalizer emailNormalizer;
    private final EmailPreFilter emailPreFilter;

    private static final int GEMINI_CONCURRENCY_LIMIT = 15;

    public List<GeminiEmailResponseDTO> getPurchaseEmails(Long userId, Integer maxResults) throws IOException {
        GoogleAccess googleAccess = googleAccessRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalArgumentException("User has no Google access configured"));

        if (!googleAccess.isGmailAccessGranted()) {
            log.info("Gmail access not granted for userId: {}", userId);
            return Collections.emptyList();
        }

        String accessToken = tokenRefreshService.getValidAccessToken(googleAccess);
        Gmail gmail = createGmailService(accessToken);

        List<Message> messages = fetchMessageIds(gmail, userId, maxResults);

        if (messages.isEmpty()) {
            log.info("No messages found for userId: {}", userId);
            return Collections.emptyList();
        }

        return processMessagesConcurrently(gmail, messages);
    }

    private List<Message> fetchMessageIds(Gmail gmail, Long userId, Integer maxResults) throws IOException {
        String query = buildSafeQuery();
        log.info("Fetching emails for userId: {} with query: {}", userId, query);

        List<Message> allMessages = new ArrayList<>();
        String pageToken = null;

        do {
            ListMessagesResponse response = gmail.users().messages()
                    .list("me")
                    .setQ(query)
                    .setPageToken(pageToken)
                    .setMaxResults(100L)
                    .execute();

            if (response.getMessages() != null) {
                allMessages.addAll(response.getMessages());
            }

            pageToken = response.getNextPageToken();

        } while (pageToken != null && (maxResults == null || allMessages.size() < maxResults));

        log.info("Found total {} emails matching query for userId: {}", allMessages.size(), userId);
        return allMessages;
    }

    private List<GeminiEmailResponseDTO> processMessagesConcurrently(Gmail gmail, List<Message> messages) {
        ExecutorService executor = Executors.newFixedThreadPool(GEMINI_CONCURRENCY_LIMIT);

        Map<String, GeminiEmailResponseDTO> uniqueTransactions = new ConcurrentHashMap<>();

        AtomicInteger totalProcessed = new AtomicInteger(0);
        AtomicInteger preFiltered = new AtomicInteger(0);
        AtomicInteger sentToAI = new AtomicInteger(0);
        AtomicInteger aiRejected = new AtomicInteger(0);
        AtomicInteger finalAccepted = new AtomicInteger(0);

        try {
            List<CompletableFuture<Void>> futures = messages.stream()
                    .map(msg -> CompletableFuture.runAsync(() -> {
                        try {
                            ProcessingStats stats = processSingleMessage(gmail, msg, uniqueTransactions);

                            totalProcessed.incrementAndGet();
                            if (stats.preFiltered)
                                preFiltered.incrementAndGet();
                            if (stats.sentToAI)
                                sentToAI.incrementAndGet();
                            if (stats.aiRejected)
                                aiRejected.incrementAndGet();
                            if (stats.finalAccepted)
                                finalAccepted.incrementAndGet();

                        } catch (Exception e) {
                            log.warn("Failed to process message {}: {}", msg.getId(), e.getMessage());
                        }
                    }, executor))
                    .collect(Collectors.toList());

            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

            log.info(
                    "Processing summary - Total: {}, Pre-filtered out: {}, Sent to AI: {}, AI rejected: {}, Final accepted: {}",
                    totalProcessed.get(), preFiltered.get(), sentToAI.get(), aiRejected.get(), finalAccepted.get());

            double filterRate = preFiltered.get() * 100.0 / totalProcessed.get();
            log.info("Pre-filter effectiveness: {:.1f}% (saved {} Gemini calls)", filterRate, preFiltered.get());

        } finally {
            executor.shutdown();
        }

        return uniqueTransactions.values().stream()
                .sorted(this::compareByDateDesc)
                .collect(Collectors.toList());
    }

    private ProcessingStats processSingleMessage(
            Gmail gmail,
            Message msgSummary,
            Map<String, GeminiEmailResponseDTO> resultContainer) throws IOException {

        ProcessingStats stats = new ProcessingStats();

        Message fullMessage = gmail.users().messages()
                .get("me", msgSummary.getId())
                .setFormat("full")
                .execute();

        NormalizedEmail normalized = emailNormalizer.normalize(fullMessage);

        if (!emailPreFilter.shouldProcessWithAI(normalized)) {
            log.debug("Email {} filtered out (likely marketing)", msgSummary.getId());
            stats.preFiltered = true;
            return stats;
        }

        stats.sentToAI = true;

        GeminiEmailResponseDTO dto = geminiService.extractMailData(normalized);

        if (!isValidTransaction(dto)) {
            log.debug("Email {} rejected by AI or validation", msgSummary.getId());
            stats.aiRejected = true;
            return stats;
        }

        String dedupeKey = generateDedupeKey(dto);
        if (resultContainer.putIfAbsent(dedupeKey, dto) == null) {
            stats.finalAccepted = true;
            log.debug("Email {} accepted as transaction", msgSummary.getId());
        }

        return stats;
    }

    private boolean isValidTransaction(GeminiEmailResponseDTO dto) {
        if (dto == null)
            return false;
        if (!dto.isTransaction())
            return false;

        if (dto.getTotalAmount() == null || parseDouble(dto.getTotalAmount()) <= 0) {
            log.debug("Invalid transaction: no valid amount");
            return false;
        }

        if (parseDouble(dto.getTotalAmount()) > 1_000_000) {
            log.debug("Invalid transaction: amount too high ({})", dto.getTotalAmount());
            return false;
        }

        if (dto.getShopName() == null || dto.getShopName().isBlank()) {
            log.debug("Invalid transaction: no shop name");
            return false;
        }

        return true;
    }

    private String generateDedupeKey(GeminiEmailResponseDTO dto) {
        if (dto.getTransactionId() != null && !dto.getTransactionId().isBlank()) {
            return "txn:" + dto.getTransactionId();
        }

        return String.format("manual:%s|%s|%.2f",
                dto.getDate() != null ? dto.getDate() : "unknown",
                dto.getShopName() != null ? dto.getShopName() : "unknown",
                dto.getTotalAmount() != null ? dto.getTotalAmount() : 0.0);
    }

    private String buildSafeQuery() {
        return "category:purchases OR subject:(faktura OR paragon OR receipt OR invoice OR payment) newer_than:1m";
    }

    private Gmail createGmailService(String accessToken) {
        GoogleCredential credential = new GoogleCredential().setAccessToken(accessToken);
        return new Gmail.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance(), credential)
                .setApplicationName("Savvio")
                .build();
    }

    private int compareByDateDesc(GeminiEmailResponseDTO a, GeminiEmailResponseDTO b) {
        try {
            LocalDate dateA = (a.getDate() != null && !a.getDate().isBlank())
                    ? LocalDate.parse(a.getDate())
                    : LocalDate.MIN;
            LocalDate dateB = (b.getDate() != null && !b.getDate().isBlank())
                    ? LocalDate.parse(b.getDate())
                    : LocalDate.MIN;
            return dateB.compareTo(dateA);
        } catch (Exception e) {
            log.warn("Date comparison failed", e);
            return 0;
        }
    }

    private static class ProcessingStats {
        boolean preFiltered = false;
        boolean sentToAI = false;
        boolean aiRejected = false;
        boolean finalAccepted = false;
    }
}
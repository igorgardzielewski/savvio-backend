package com.savvio.savvio.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.savvio.savvio.dto.CreateTransactionDTO;
import com.savvio.savvio.dto.ImageProcessDTO;
import com.savvio.savvio.dto.UpdateTransactionDTO;
import com.savvio.savvio.dto.TransactionResponseDTO;
import com.savvio.savvio.exception.BadRequestException;
import com.savvio.savvio.model.SavvioUser;
import com.savvio.savvio.repository.UserRepository;
import com.savvio.savvio.service.GeminiService;
import com.savvio.savvio.service.TransactionService;
import com.savvio.savvio.service.UsageLimitService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/transactions")
@RequiredArgsConstructor
@Slf4j
public class TransactionController {
    private final TransactionService transactionService;
    private final ObjectMapper objectMapper;
    private final GeminiService geminiService;
    private final UsageLimitService usageLimitService;
    private final UserRepository userRepository;

    @PostMapping("/create")
    public ResponseEntity<TransactionResponseDTO> createTransaction(
            @AuthenticationPrincipal SavvioUser user,
            @RequestBody CreateTransactionDTO dto) throws JsonProcessingException {
        try {
            String dtoJson = objectMapper.writeValueAsString(dto);
            log.info("CreateTransaction request: userId={}, dto={}", user != null ? user.getId() : null, dtoJson);

            return ResponseEntity.ok(transactionService.createTransaction(user, dto));
        } catch (Exception e) {
            log.error("CreateTransaction failed: userId={}, dto={}, error={}",
                    user != null ? user.getId() : null,
                    dto,
                    e.getMessage(), e);
            throw e;
        }
    }

    @GetMapping("/all")
    public ResponseEntity<Map<String, List<TransactionResponseDTO>>> getAllTransactions(
            @AuthenticationPrincipal SavvioUser user) {
        return ResponseEntity.ok(transactionService.getAllTransactions(user));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTransaction(
            @AuthenticationPrincipal SavvioUser user,
            @PathVariable Long id) {
        try {
            log.info("DeleteTransaction request: userId={}, transactionId={}", user != null ? user.getId() : null, id);
            transactionService.deleteTransaction(user, id);
            return ResponseEntity.noContent().build();
        } catch (Exception e) {
            log.error("DeleteTransaction failed: userId={}, transactionId={}, error={}",
                    user != null ? user.getId() : null,
                    id,
                    e.getMessage(), e);
            throw e;
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<TransactionResponseDTO> updateTransaction(
            @AuthenticationPrincipal SavvioUser user,
            @PathVariable Long id,
            @RequestBody UpdateTransactionDTO dto) throws JsonProcessingException {
        try {
            String dtoJson = objectMapper.writeValueAsString(dto);
            log.info("UpdateTransaction request: userId={}, transactionId={}, dto={}",
                    user != null ? user.getId() : null, id, dtoJson);

            return ResponseEntity.ok(transactionService.updateTransaction(user, id, dto));
        } catch (Exception e) {
            log.error("UpdateTransaction failed: userId={}, transactionId={}, dto={}, error={}",
                    user != null ? user.getId() : null,
                    id,
                    dto,
                    e.getMessage(), e);
            throw e;
        }
    }

    @PostMapping("/process-receipt")
    public ResponseEntity<TransactionResponseDTO> processReceipt(
            @AuthenticationPrincipal SavvioUser user,
            @RequestBody ImageProcessDTO dto) {
        try {
            SavvioUser managedUser = userRepository.findById(user.getId())
                    .orElseThrow(() -> new RuntimeException("User not found"));

            if (!usageLimitService.canUseOcr(managedUser)) {
                throw new BadRequestException("ocrLimit",
                        "Daily OCR limit reached. Upgrade to premium for unlimited access.");
            }

            TransactionResponseDTO result = geminiService.extractReceiptStructured(user, dto);
            usageLimitService.incrementOcrUsage(managedUser);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("ProcessReceipt failed: userId={}, error={}",
                    user != null ? user.getId() : null,
                    e.getMessage(), e);
            throw e;
        }
    }
}

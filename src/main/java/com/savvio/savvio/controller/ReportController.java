package com.savvio.savvio.controller;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.savvio.savvio.dto.ReportDTO;
import com.savvio.savvio.model.SavvioUser;
import com.savvio.savvio.service.ReportService;

@RestController
@RequestMapping("/api/report")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/{budgetId}")
    public ResponseEntity<ReportDTO> getReport(@PathVariable Long budgetId, @AuthenticationPrincipal SavvioUser user) {
        return ResponseEntity.ok(reportService.getReport(budgetId, user));
    }

}

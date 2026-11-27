package com.wallet.wallet.internal.controller;

import com.wallet.common.response.ApiResponse;
import com.wallet.wallet.internal.dto.ReconciliationReport;
import com.wallet.wallet.internal.service.ReconciliationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Mutabakatı zamanlanmış job'u beklemeden elle çalıştırmak için.
 * Not: Kimlik doğrulama (Adım 2.11) eklenince sadece yöneticiler erişebilecek.
 */
@RestController
@RequestMapping("/api/admin/reconciliation")
class ReconciliationController {

    private final ReconciliationService reconciliationService;

    ReconciliationController(ReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    @PostMapping
    ResponseEntity<ApiResponse<ReconciliationReport>> run() {
        ReconciliationReport report = reconciliationService.reconcile();
        String message = report.consistent() ? "Tutarsızlık yok" : "Tutarsızlık bulundu";
        return ResponseEntity.ok(ApiResponse.success(message, report));
    }
}

package com.wallet.wallet.internal.controller;

import com.wallet.common.response.ApiResponse;
import com.wallet.wallet.internal.service.WalletService;
import com.wallet.wallet.internal.dto.TransferRequest;
import com.wallet.wallet.internal.dto.TransferResponse;
import com.wallet.wallet.internal.dto.WalletSummaryDTO;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/wallet")
class WalletController {

    private final WalletService walletService;

    WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    @GetMapping
    ResponseEntity<WalletSummaryDTO> getWallet() {
        return ResponseEntity.ok(walletService.getWalletSummary());
    }

    /**
     * required = false: başlık yoksa Spring kendi hatasını fırlatmasın; eksikliği servis
     * {@code IDEMPOTENCY_KEY_REQUIRED} ile, diğer hatalarla aynı formatta bildirir.
     */
    @PostMapping("/transfers")
    ResponseEntity<ApiResponse<TransferResponse>> transfer(
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody TransferRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Transfer tamamlandı",
                walletService.transfer(idempotencyKey, request)));
    }
}

package com.wallet.wallet.internal.web;

import com.wallet.wallet.internal.service.WalletService;
import com.wallet.wallet.internal.web.dto.WalletSummaryDTO;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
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
}

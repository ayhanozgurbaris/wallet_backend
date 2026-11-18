package com.wallet.modules.wallet.controller;

import com.wallet.modules.wallet.dto.WalletSummaryDTO;
import com.wallet.modules.wallet.service.WalletService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/wallet")
public class WalletController {

    private final WalletService walletService;

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    @GetMapping
    public ResponseEntity<WalletSummaryDTO> getWallet() {
        return ResponseEntity.ok(walletService.getWalletSummary());
    }
}

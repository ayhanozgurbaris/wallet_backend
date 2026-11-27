package com.wallet.wallet.internal.service;

import com.wallet.wallet.internal.web.dto.TransferRequest;
import com.wallet.wallet.internal.web.dto.TransferResponse;
import com.wallet.wallet.internal.web.dto.WalletSummaryDTO;

public interface WalletService {

    WalletSummaryDTO getWalletSummary();

    /** Giriş yapmış kullanıcının cüzdanından başka bir cüzdana para gönderir. */
    TransferResponse transfer(TransferRequest request);
}

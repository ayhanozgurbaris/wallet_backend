package com.wallet.wallet.internal.service;

import com.wallet.wallet.internal.dto.TransferRequest;
import com.wallet.wallet.internal.dto.TransferResponse;
import com.wallet.wallet.internal.dto.WalletSummaryDTO;

/**
 * Wallet modülünün servis sözleşmesi. Controller ve event dinleyicileri sadece bu interface'i kullanır.
 * Implementasyon: {@link WalletServiceImpl}.
 */
public interface WalletService {

    /**
     * Giriş yapmış kullanıcının cüzdan özeti ve son 20 hareketi.
     *
     * @throws WalletNotFoundException kullanıcının cüzdanı yoksa (404)
     */
    WalletSummaryDTO getWalletSummary();

    /**
     * Giriş yapmış kullanıcının cüzdanından başka bir cüzdana para gönderir.
     * Tek transaction'dır: iki bakiye ve iki ledger satırı ya birlikte kaydedilir ya hiç.
     * Eşzamanlı transferlere karşı güvenlidir.
     *
     * @throws TransferRejectedException alıcı yoksa (404), aynı cüzdansa, para birimi farklıysa
     *                                   veya bakiye yetersizse (422)
     */
    TransferResponse transfer(TransferRequest request);

    /**
     * Kullanıcıya 0 bakiyeli TRY cüzdanı açar. Idempotent: kullanıcının cüzdanı zaten varsa
     * hiçbir şey yapmaz (aynı event iki kez gelirse ikinci cüzdan açılmaz).
     */
    void openWalletFor(Long userId);
}

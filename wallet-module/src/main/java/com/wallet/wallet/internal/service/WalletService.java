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
     * Tek transaction'dır: iki bakiye, iki ledger satırı ve idempotency kaydı ya birlikte kaydedilir ya hiç.
     * Eşzamanlı transferlere karşı güvenlidir.
     * <p>
     * <b>Idempotent:</b> Aynı kullanıcı aynı {@code idempotencyKey} ile aynı isteği tekrar gönderirse
     * para tekrar gönderilmez; ilk başarılı transferin yanıtı aynen döner. Sadece başarılı transferler
     * hatırlanır: reddedilen bir transferin anahtarı tekrar kullanılabilir.
     *
     * @param idempotencyKey istemcinin her yeni transfer için ürettiği benzersiz anahtar (ör. UUID), en fazla 64 karakter
     * @throws IdempotencyKeyException   anahtar yoksa veya çok uzunsa (400), daha önce farklı bir
     *                                   istekle kullanıldıysa (422), aynı anahtarla başka bir istek şu an işleniyorsa (409)
     * @throws TransferRejectedException alıcı yoksa (404), aynı cüzdansa, para birimi farklıysa
     *                                   veya bakiye yetersizse (422)
     */
    TransferResponse transfer(String idempotencyKey, TransferRequest request);

    /**
     * Kullanıcıya 0 bakiyeli TRY cüzdanı açar. Idempotent: kullanıcının cüzdanı zaten varsa
     * hiçbir şey yapmaz (aynı event iki kez gelirse ikinci cüzdan açılmaz).
     */
    void openWalletFor(Long userId);
}

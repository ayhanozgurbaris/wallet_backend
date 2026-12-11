package com.wallet.wallet.internal.service.impl;

import com.wallet.wallet.internal.entity.TransferIdempotencyKey;
import com.wallet.wallet.internal.enums.WalletTransactionType;
import com.wallet.wallet.internal.exception.IdempotencyKeyException;
import com.wallet.wallet.internal.repository.TransferIdempotencyKeyRepository;
import com.wallet.wallet.internal.service.TransferFingerprint;
import org.springframework.dao.DataIntegrityViolationException;
import java.util.Optional;
import com.wallet.wallet.internal.exception.TransferRejectedException;
import com.wallet.wallet.internal.exception.WalletNotFoundException;
import com.wallet.wallet.internal.mapper.WalletMapper;
import com.wallet.common.exception.BusinessException;
import com.wallet.wallet.internal.service.TransferMetrics;
import com.wallet.wallet.internal.service.WalletNumberGenerator;
import com.wallet.wallet.internal.service.WalletService;

import com.wallet.user.UserApi;
import com.wallet.user.UserSummary;
import com.wallet.wallet.internal.entity.Wallet;
import com.wallet.wallet.internal.repository.WalletRepository;
import com.wallet.wallet.internal.entity.WalletTransaction;
import com.wallet.wallet.internal.repository.WalletTransactionRepository;
import com.wallet.wallet.internal.dto.TransferRequest;
import com.wallet.wallet.internal.dto.TransferResponse;
import com.wallet.wallet.internal.dto.WalletSummaryDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
class WalletServiceImpl implements WalletService {

    private static final Logger log = LoggerFactory.getLogger(WalletServiceImpl.class);
    private static final String DEFAULT_CURRENCY = "TRY";
    private static final int MAX_IDEMPOTENCY_KEY_LENGTH = 64;

    private final UserApi userApi;
    private final WalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;
    private final TransferIdempotencyKeyRepository idempotencyKeyRepository;
    private final WalletMapper walletMapper;
    private final WalletNumberGenerator walletNumberGenerator;
    private final TransferMetrics transferMetrics;

    WalletServiceImpl(UserApi userApi, WalletRepository walletRepository,
                      WalletTransactionRepository transactionRepository,
                      TransferIdempotencyKeyRepository idempotencyKeyRepository, WalletMapper walletMapper,
                      WalletNumberGenerator walletNumberGenerator, TransferMetrics transferMetrics) {
        this.userApi = userApi;
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.idempotencyKeyRepository = idempotencyKeyRepository;
        this.walletMapper = walletMapper;
        this.walletNumberGenerator = walletNumberGenerator;
        this.transferMetrics = transferMetrics;
    }

    @Override
    @Transactional
    public void openWalletFor(Long userId) {
        // Şu an olay bir kez gelir, ama outbox/mesaj kuyruğu ile (Adım 2.8) "en az bir kez"
        // teslimat olacak ve aynı olay tekrar gelebilecek.
        if (walletRepository.findIdByUserId(userId).isPresent()) {
            log.info("Kullanıcı {} için cüzdan zaten var, atlanıyor", userId);
            return;
        }

        Wallet wallet = walletRepository.save(new Wallet(userId, walletNumberGenerator.next(), DEFAULT_CURRENCY));
        log.info("Kullanıcı {} için cüzdan açıldı: {}", userId, wallet.getWalletNumber());
    }

    @Override
    public WalletSummaryDTO getWalletSummary() {
        UserSummary user = userApi.currentUser();
        Wallet wallet = walletRepository.findByUserId(user.id())
                .orElseThrow(WalletNotFoundException::new);
        List<WalletTransaction> transactions =
                transactionRepository.findTop20ByWalletIdOrderByCreatedAtDescIdDesc(wallet.getId());

        return walletMapper.toSummary(wallet, user, transactions);
    }

    /**
     * Sınıftaki readOnly = true varsayılanını burada eziyoruz, çünkü bu metot yazıyor.
     * Exception olursa @Transactional o ana kadarki tüm değişiklikleri geri alır.
     */
    @Override
    @Transactional
    public TransferResponse transfer(String idempotencyKey, TransferRequest request) {
        try {
            String key = validateKey(idempotencyKey);
            UserSummary user = userApi.currentUser();
            String fingerprint = TransferFingerprint.of(request);

            // 1) Bu anahtar daha önce başarılı bir transferde kullanıldı mı?
            Optional<TransferIdempotencyKey> previous = idempotencyKeyRepository.findByUserIdAndIdempotencyKey(user.id(), key);
            if (previous.isPresent()) {
                return replay(previous.get(), fingerprint);
            }

            // 2) Anahtarı, para hareket etmeden ÖNCE sahiplen. Aynı anda gelen iki kopya 1. adımı
            //    birlikte geçebilir (ikisi de "kayıt yok" görür). Ama unique kısıt yüzünden sadece biri
            //    bu satırı yazabilir; diğeri ilki commit olana kadar bekler, sonra kısıt hatası alır.
            UUID transferId = UUID.randomUUID();
            claim(new TransferIdempotencyKey(user.id(), key, fingerprint, transferId));

            // 3) Transferi yap. Hata olursa idempotency satırı da rollback olur, anahtar boşa çıkar.
            TransferResponse response = doTransfer(user, request, transferId);
            transferMetrics.succeeded();
            log.info("Transfer tamamlandı: transferId={} toWallet={} amount={}",
                    response.transferId(), response.toWalletNumber(), response.amount());
            return response;
        } catch (BusinessException e) {
            transferMetrics.rejected(e.getCode());
            throw e;
        }
    }

    private static String validateKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw IdempotencyKeyException.required();
        }
        String key = idempotencyKey.trim();
        if (key.length() > MAX_IDEMPOTENCY_KEY_LENGTH) {
            throw IdempotencyKeyException.tooLong(MAX_IDEMPOTENCY_KEY_LENGTH);
        }
        return key;
    }

    /** Tekrar gelen istek: para tekrar gönderilmez, ilk transferin yanıtı ledger'dan üretilir. */
    private TransferResponse replay(TransferIdempotencyKey previous, String fingerprint) {
        if (!previous.getRequestFingerprint().equals(fingerprint)) {
            throw IdempotencyKeyException.reusedWithDifferentRequest();
        }
        WalletTransaction outgoingLeg = transactionRepository
                .findByTransferIdAndType(previous.getTransferId(), WalletTransactionType.TRANSFER_OUT)
                .orElseThrow(() -> new IllegalStateException(
                        "Idempotency kaydının transferi ledger'da yok: " + previous.getTransferId()));
        Wallet to = walletRepository.findById(outgoingLeg.getCounterpartyWalletId())
                .orElseThrow(WalletNotFoundException::new);

        transferMetrics.replayed();
        log.info("Tekrar eden transfer isteği, para gönderilmedi: transferId={}", previous.getTransferId());
        return walletMapper.toTransferResponse(outgoingLeg, to);
    }

    private void claim(TransferIdempotencyKey idempotencyKey) {
        try {
            // saveAndFlush: INSERT'i commit'i beklemeden hemen çalıştır, kısıt hatası BURADA ortaya çıksın.
            idempotencyKeyRepository.saveAndFlush(idempotencyKey);
        } catch (DataIntegrityViolationException e) {
            throw IdempotencyKeyException.inProgress();
        }
    }

    private TransferResponse doTransfer(UserSummary user, TransferRequest request, UUID transferId) {
        // 1) Önce sadece ID'leri bul (kilit yok, entity yüklenmez).
        Long fromId = walletRepository.findIdByUserId(user.id())
                .orElseThrow(WalletNotFoundException::new);
        Long toId = walletRepository.findIdByWalletNumber(request.toWalletNumber().trim())
                .orElseThrow(TransferRejectedException::receiverNotFound);
        if (fromId.equals(toId)) {
            throw TransferRejectedException.sameWallet();
        }

        // 2) İki cüzdanı da kilitle. Kilitler HER ZAMAN küçük ID'den büyüğe doğru alınır:
        //    A→B ve B→A transferleri aynı anda gelirse ikisi de önce aynı satırı kilitlemeye çalışır,
        //    biri bekler. Sıra rastgele olsaydı biri A'yı, diğeri B'yi tutup birbirini sonsuza kadar
        //    bekleyebilirdi (deadlock).
        Wallet first = lock(Math.min(fromId, toId));
        Wallet second = lock(Math.max(fromId, toId));
        Wallet from = first.getId().equals(fromId) ? first : second;
        Wallet to = from == first ? second : first;

        // 3) İş kuralları. Bakiye artık kilitli olduğu için bu kontrol ile aşağıdaki debit arasında
        //    başka bir transfer bakiyeyi değiştiremez.
        if (!from.getCurrency().equals(to.getCurrency())) {
            throw TransferRejectedException.currencyMismatch();
        }
        if (from.getBalance().compareTo(request.amount()) < 0) {
            throw TransferRejectedException.insufficientBalance();
        }

        // 4) Bakiyeleri değiştir ve iki ledger satırını yaz.
        //    save() çağırmıyoruz: entity transaction içinde yüklendiği için Hibernate değişikliği
        //    kendisi fark eder (dirty checking) ve commit sırasında UPDATE çalıştırır.
        from.debit(request.amount());
        to.credit(request.amount());
        transactionRepository.save(WalletTransaction.transferOut(from, to, transferId, request.amount(), request.description()));
        transactionRepository.save(WalletTransaction.transferIn(to, from, transferId, request.amount(), request.description()));

        return walletMapper.toTransferResponse(transferId, to, request.amount(), from.getBalance());
    }

    private Wallet lock(Long walletId) {
        return walletRepository.findByIdForUpdate(walletId).orElseThrow(WalletNotFoundException::new);
    }
}

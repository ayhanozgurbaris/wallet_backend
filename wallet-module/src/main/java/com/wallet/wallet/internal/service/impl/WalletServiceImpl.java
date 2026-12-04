package com.wallet.wallet.internal.service.impl;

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

    private final UserApi userApi;
    private final WalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;
    private final WalletMapper walletMapper;
    private final WalletNumberGenerator walletNumberGenerator;
    private final TransferMetrics transferMetrics;

    WalletServiceImpl(UserApi userApi, WalletRepository walletRepository,
                      WalletTransactionRepository transactionRepository, WalletMapper walletMapper,
                      WalletNumberGenerator walletNumberGenerator, TransferMetrics transferMetrics) {
        this.userApi = userApi;
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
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
    public TransferResponse transfer(TransferRequest request) {
        try {
            TransferResponse response = doTransfer(request);
            transferMetrics.succeeded();
            log.info("Transfer tamamlandı: transferId={} toWallet={} amount={}",
                    response.transferId(), response.toWalletNumber(), response.amount());
            return response;
        } catch (BusinessException e) {
            transferMetrics.rejected(e.getCode());
            throw e;
        }
    }

    private TransferResponse doTransfer(TransferRequest request) {
        UserSummary user = userApi.currentUser();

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
        UUID transferId = UUID.randomUUID();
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

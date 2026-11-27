package com.wallet.wallet.internal.service;

import com.wallet.user.UserApi;
import com.wallet.user.UserSummary;
import com.wallet.wallet.internal.persistence.Wallet;
import com.wallet.wallet.internal.persistence.WalletRepository;
import com.wallet.wallet.internal.persistence.WalletTransaction;
import com.wallet.wallet.internal.persistence.WalletTransactionRepository;
import com.wallet.wallet.internal.web.dto.TransferRequest;
import com.wallet.wallet.internal.web.dto.TransferResponse;
import com.wallet.wallet.internal.web.dto.WalletSummaryDTO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
class WalletServiceImpl implements WalletService {

    private final UserApi userApi;
    private final WalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;
    private final WalletMapper walletMapper;

    WalletServiceImpl(UserApi userApi, WalletRepository walletRepository,
                      WalletTransactionRepository transactionRepository, WalletMapper walletMapper) {
        this.userApi = userApi;
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.walletMapper = walletMapper;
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
     * Para transferi. Metodun tamamı TEK bir veritabanı transaction'ı:
     * ya iki bakiye güncellemesi ve iki ledger satırı birlikte kaydedilir,
     * ya da (herhangi bir adımda exception olursa) hiçbiri kaydedilmez.
     * <p>
     * Sınıftaki readOnly = true varsayılanını burada eziyoruz, çünkü bu metot yazıyor.
     */
    @Override
    @Transactional
    public TransferResponse transfer(TransferRequest request) {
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

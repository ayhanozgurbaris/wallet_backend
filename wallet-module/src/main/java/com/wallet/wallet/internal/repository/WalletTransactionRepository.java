package com.wallet.wallet.internal.repository;

import com.wallet.wallet.internal.dto.BalanceMismatch;
import com.wallet.wallet.internal.dto.TransferMismatch;
import com.wallet.wallet.internal.entity.WalletTransaction;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.wallet.wallet.internal.enums.WalletTransactionType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WalletTransactionRepository extends JpaRepository<WalletTransaction, Long> {

    // select ... where wallet_id = ? order by created_at desc, id desc limit 20
    List<WalletTransaction> findTop20ByWalletIdOrderByCreatedAtDescIdDesc(Long walletId);

    // Bir transferin tek bir bacağı (ör. gönderen taraf: TRANSFER_OUT).
    Optional<WalletTransaction> findByTransferIdAndType(UUID transferId, WalletTransactionType type);

    /**
     * Mutabakat kontrolü 1: Bakiyesi hareketlerinin toplamına eşit olmayan cüzdanlar.
     * <p>
     * Bakiye ve toplam TEK sorguda hesaplanır. Böylece veritabanı ikisini aynı anın
     * görüntüsünden (snapshot) okur; arada gerçekleşen bir transfer yanlış alarm üretmez.
     * İki ayrı sorgu olsaydı, aralarında commit olan bir transfer "tutarsızlık" gibi görünebilirdi.
     * <p>
     * {@code select new ...}: sonucu entity yerine doğrudan record'a doldurur (constructor projection).
     */
    @Query("""
            select new com.wallet.wallet.internal.dto.BalanceMismatch(w.id, w.balance, coalesce(sum(t.amount), 0))
            from Wallet w
            left join WalletTransaction t on t.walletId = w.id
            group by w.id, w.balance
            having w.balance <> coalesce(sum(t.amount), 0)
            order by w.id
            """)
    List<BalanceMismatch> findBalanceMismatches();

    /**
     * Mutabakat kontrolü 2: Bacak sayısı 2 olmayan veya bacak toplamı 0 olmayan transferler.
     */
    @Query("""
            select new com.wallet.wallet.internal.dto.TransferMismatch(t.transferId, count(t), sum(t.amount))
            from WalletTransaction t
            where t.transferId is not null
            group by t.transferId
            having count(t) <> 2 or sum(t.amount) <> 0
            """)
    List<TransferMismatch> findTransferMismatches();
}

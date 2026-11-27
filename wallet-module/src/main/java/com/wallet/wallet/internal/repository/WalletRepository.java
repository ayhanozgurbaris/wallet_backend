package com.wallet.wallet.internal.repository;

import com.wallet.wallet.internal.entity.Wallet;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface WalletRepository extends JpaRepository<Wallet, Long> {

    Optional<Wallet> findByUserId(Long userId);

    // Sadece ID'yi döner, entity'yi yüklemez. Transferde önce ID'ler bulunur,
    // sonra cüzdanlar kilitlenerek yüklenir (bkz. findByIdForUpdate).
    @Query("select w.id from Wallet w where w.userId = :userId")
    Optional<Long> findIdByUserId(Long userId);

    @Query("select w.id from Wallet w where w.walletNumber = :walletNumber")
    Optional<Long> findIdByWalletNumber(String walletNumber);

    /**
     * Cüzdanı satır kilidiyle yükler: select ... for update.
     * Kilidi tutan transaction bitene kadar başka bir transaction aynı satırı kilitleyemez, bekler.
     * Böylece aynı cüzdan üzerindeki iki transfer bakiyeyi aynı anda okuyup birbirinin üzerine yazamaz.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from Wallet w where w.id = :id")
    Optional<Wallet> findByIdForUpdate(Long id);
}

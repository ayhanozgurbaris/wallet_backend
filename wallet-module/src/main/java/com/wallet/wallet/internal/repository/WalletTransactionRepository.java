package com.wallet.wallet.internal.repository;

import com.wallet.wallet.internal.entity.WalletTransaction;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WalletTransactionRepository extends JpaRepository<WalletTransaction, Long> {

    // select ... where wallet_id = ? order by created_at desc, id desc limit 20
    List<WalletTransaction> findTop20ByWalletIdOrderByCreatedAtDescIdDesc(Long walletId);
}

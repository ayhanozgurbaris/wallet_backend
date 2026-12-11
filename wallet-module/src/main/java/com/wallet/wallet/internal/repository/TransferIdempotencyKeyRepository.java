package com.wallet.wallet.internal.repository;

import com.wallet.wallet.internal.entity.TransferIdempotencyKey;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TransferIdempotencyKeyRepository extends JpaRepository<TransferIdempotencyKey, Long> {

    Optional<TransferIdempotencyKey> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);
}

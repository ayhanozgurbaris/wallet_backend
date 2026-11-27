package com.wallet.wallet.internal.entity;

import com.wallet.wallet.internal.enums.WalletTransactionType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Cüzdan hareketi (ledger satırı). Oluşturulduktan sonra değiştirilmez: setter yok,
 * tüm kolonlar updatable = false.
 */
@Entity
@Table(name = "wallet_transactions", schema = "wallet")
public class WalletTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "wallet_id", nullable = false, updatable = false)
    private Long walletId;

    @Column(name = "transfer_id", updatable = false)
    private UUID transferId;

    // Enum veritabanına adıyla ("TRANSFER_OUT") yazılır. ORDINAL (0, 1, 2) kullanılmaz:
    // enum'a yeni bir değer araya eklenirse eski kayıtların anlamı değişir.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private WalletTransactionType type;

    @Column(nullable = false, precision = 19, scale = 2, updatable = false)
    private BigDecimal amount;

    @Column(name = "balance_after", nullable = false, precision = 19, scale = 2, updatable = false)
    private BigDecimal balanceAfter;

    @Column(length = 140, updatable = false)
    private String description;

    @Column(name = "counterparty_wallet_id", updatable = false)
    private Long counterpartyWalletId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected WalletTransaction() {
    }

    private WalletTransaction(Wallet wallet, UUID transferId, WalletTransactionType type, BigDecimal amount,
                              String description, Long counterpartyWalletId) {
        this.walletId = wallet.getId();
        this.transferId = transferId;
        this.type = type;
        this.amount = amount;
        this.balanceAfter = wallet.getBalance();
        this.description = description;
        this.counterpartyWalletId = counterpartyWalletId;
        this.createdAt = Instant.now();
    }

    /** Gönderen tarafın hareketi. Cüzdan önce debit edilmiş olmalı (balanceAfter için). */
    public static WalletTransaction transferOut(Wallet from, Wallet to, UUID transferId,
                                                BigDecimal amount, String description) {
        return new WalletTransaction(from, transferId, WalletTransactionType.TRANSFER_OUT,
                amount.negate(), description, to.getId());
    }

    /** Alıcı tarafın hareketi. Cüzdan önce credit edilmiş olmalı (balanceAfter için). */
    public static WalletTransaction transferIn(Wallet to, Wallet from, UUID transferId,
                                               BigDecimal amount, String description) {
        return new WalletTransaction(to, transferId, WalletTransactionType.TRANSFER_IN,
                amount, description, from.getId());
    }

    public Long getId() { return id; }
    public Long getWalletId() { return walletId; }
    public UUID getTransferId() { return transferId; }
    public WalletTransactionType getType() { return type; }
    public BigDecimal getAmount() { return amount; }
    public BigDecimal getBalanceAfter() { return balanceAfter; }
    public String getDescription() { return description; }
    public Long getCounterpartyWalletId() { return counterpartyWalletId; }
    public Instant getCreatedAt() { return createdAt; }
}

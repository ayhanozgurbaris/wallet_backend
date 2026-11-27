package com.wallet.wallet.internal.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * wallet.wallets tablosunun Java karşılığı.
 */
@Entity
@Table(name = "wallets", schema = "wallet")
public class Wallet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Cüzdan sahibinin ID'si. Bilerek {@code @ManyToOne User user} DEĞİL:
     * User başka bir modülün internal sınıfı, buradan görünmez ve görünmemeli.
     * Kullanıcı bilgisi gerektiğinde bu ID ile UserApi'ye sorulur.
     */
    @Column(name = "user_id", nullable = false, unique = true, updatable = false)
    private Long userId;

    @Column(name = "wallet_number", nullable = false, unique = true, length = 34, updatable = false)
    private String walletNumber;

    // Para için asla double/float kullanılmaz (0.1 + 0.2 != 0.3); her zaman BigDecimal.
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balance;

    @Column(nullable = false, length = 3, updatable = false)
    private String currency;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Wallet() {
    }

    public Wallet(Long userId, String walletNumber, String currency) {
        this.userId = userId;
        this.walletNumber = walletNumber;
        this.currency = currency;
        this.balance = BigDecimal.ZERO;
        this.createdAt = Instant.now();
    }

    /**
     * Bakiyeyi azaltır. Yetersiz bakiye kontrolü servis katmanında yapılır;
     * buradaki kontrol "asla olmamalı" durumuna karşı son savunma hattıdır.
     */
    public void debit(BigDecimal amount) {
        BigDecimal newBalance = balance.subtract(amount);
        if (newBalance.signum() < 0) {
            throw new IllegalStateException("Bakiye negatife düşemez: wallet=" + id);
        }
        this.balance = newBalance;
    }

    public void credit(BigDecimal amount) {
        this.balance = balance.add(amount);
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getWalletNumber() { return walletNumber; }
    public BigDecimal getBalance() { return balance; }
    public String getCurrency() { return currency; }
    public Instant getCreatedAt() { return createdAt; }
}

package com.wallet.modules.wallet.dto;

import java.math.BigDecimal;
import java.util.List;

public class WalletSummaryDTO {
    private String userName;
    private String walletNumber;
    private BigDecimal balance;
    private String currency;
    private List<TransactionDTO> transactions;

    public WalletSummaryDTO() {}

    public WalletSummaryDTO(String userName, String walletNumber, BigDecimal balance, String currency, List<TransactionDTO> transactions) {
        this.userName = userName;
        this.walletNumber = walletNumber;
        this.balance = balance;
        this.currency = currency;
        this.transactions = transactions;
    }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public String getWalletNumber() { return walletNumber; }
    public void setWalletNumber(String walletNumber) { this.walletNumber = walletNumber; }

    public BigDecimal getBalance() { return balance; }
    public void setBalance(BigDecimal balance) { this.balance = balance; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public List<TransactionDTO> getTransactions() { return transactions; }
    public void setTransactions(List<TransactionDTO> transactions) { this.transactions = transactions; }

    public static class TransactionDTO {
        private Long id;
        private String title;
        private BigDecimal amount;
        private String date;

        public TransactionDTO() {}

        public TransactionDTO(Long id, String title, BigDecimal amount, String date) {
            this.id = id;
            this.title = title;
            this.amount = amount;
            this.date = date;
        }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }

        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }

        public BigDecimal getAmount() { return amount; }
        public void setAmount(BigDecimal amount) { this.amount = amount; }

        public String getDate() { return date; }
        public void setDate(String date) { this.date = date; }
    }
}

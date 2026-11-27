package com.wallet.wallet.internal.persistence;

public enum WalletTransactionType {
    /** Cüzdanın ilk bakiyesi. */
    OPENING,
    /** Başka bir cüzdana gönderilen para (tutar negatif). */
    TRANSFER_OUT,
    /** Başka bir cüzdandan gelen para (tutar pozitif). */
    TRANSFER_IN
}

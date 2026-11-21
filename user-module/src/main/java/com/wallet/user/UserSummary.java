package com.wallet.user;

/**
 * Modül dışına açılan kullanıcı görünümü. Entity değildir; dışarıya sadece ihtiyaç duyulan alanlar verilir.
 */
public record UserSummary(Long id, String fullName) {
}

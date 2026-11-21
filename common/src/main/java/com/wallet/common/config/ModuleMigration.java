package com.wallet.common.config;

/**
 * Bir modülün kendi veritabanı şemasını ve migration klasörünü tanımlar.
 * Her modül bunu bean olarak kaydeder; {@link ModuleMigrationsConfig} hepsini ayrı ayrı çalıştırır.
 * <p>
 * Her modülün kendi şeması ve kendi Flyway geçmiş tablosu vardır. Modül ileride ayrı bir
 * servise taşındığında şeması ve migration'ları olduğu gibi kendi veritabanına gider.
 * <p>
 * Kural: Bir modül başka bir modülün şemasındaki tabloya SQL ile erişmez, foreign key kurmaz.
 *
 * @param module   modül adı (log için)
 * @param schema   veritabanı şeması, ör. "wallet"
 * @param location migration klasörü, ör. "classpath:db/migration/wallet"
 */
public record ModuleMigration(String module, String schema, String location) {
}

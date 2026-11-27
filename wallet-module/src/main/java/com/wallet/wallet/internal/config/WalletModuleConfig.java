package com.wallet.wallet.internal.config;

import com.wallet.common.config.ModuleMigration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class WalletModuleConfig {

    @Bean
    ModuleMigration walletMigration() {
        return new ModuleMigration("wallet", "wallet", "classpath:db/migration/wallet");
    }
}

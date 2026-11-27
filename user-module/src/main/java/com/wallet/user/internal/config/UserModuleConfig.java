package com.wallet.user.internal.config;

import com.wallet.common.config.ModuleMigration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class UserModuleConfig {

    @Bean
    ModuleMigration userMigration() {
        return new ModuleMigration("user", "users", "classpath:db/migration/user");
    }
}

package com.wallet.common.config;

import org.flywaydb.core.Flyway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.autoconfigure.orm.jpa.EntityManagerFactoryDependsOnPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;
import java.util.List;

/**
 * Her modülün migration'larını kendi şemasında, birbirinden bağımsız çalıştırır.
 * Spring Boot'un tek Flyway otomatik yapılandırması kapalıdır (spring.flyway.enabled=false).
 */
@Configuration
public class ModuleMigrationsConfig implements InitializingBean {

    private static final Logger log = LoggerFactory.getLogger(ModuleMigrationsConfig.class);

    private final DataSource dataSource;
    private final List<ModuleMigration> migrations;

    public ModuleMigrationsConfig(DataSource dataSource, List<ModuleMigration> migrations) {
        this.dataSource = dataSource;
        this.migrations = migrations;
    }

    /**
     * JPA (Hibernate) başlamadan önce migration'ların bitmesini garanti eder.
     * Aksi halde Hibernate tabloları doğrularken (ddl-auto=validate) tablolar henüz oluşmamış olabilir.
     */
    @Bean
    static EntityManagerFactoryDependsOnPostProcessor entityManagerFactoryDependsOnModuleMigrations() {
        return new EntityManagerFactoryDependsOnPostProcessor(ModuleMigrationsConfig.class);
    }

    @Override
    public void afterPropertiesSet() {
        for (ModuleMigration m : migrations) {
            var result = Flyway.configure()
                    .dataSource(dataSource)
                    .schemas(m.schema())
                    .createSchemas(true)
                    .table("flyway_schema_history")
                    .locations(m.location())
                    .load()
                    .migrate();
            log.info("[{}] şema '{}': {} migration uygulandı", m.module(), m.schema(), result.migrationsExecuted);
        }
    }
}

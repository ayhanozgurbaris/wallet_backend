package com.wallet.common.config;

import com.wallet.common.logging.MdcTaskDecorator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * {@code @Async} metotları (ör. {@code @ApplicationModuleListener} dinleyicileri) ayrı
 * thread'lerde çalıştırmayı açar. Thread havuzunu Spring Boot otomatik yapılandırır
 * (spring.task.execution.* ayarları).
 */
@Configuration
@EnableAsync
public class AsyncConfig {

    /** Correlation ID'nin (MDC) @Async thread'lerine taşınması. */
    @Bean
    TaskDecorator mdcTaskDecorator() {
        return new MdcTaskDecorator();
    }
}

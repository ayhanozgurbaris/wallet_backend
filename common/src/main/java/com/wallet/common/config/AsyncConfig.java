package com.wallet.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * {@code @Async} metotları (ör. {@code @ApplicationModuleListener} dinleyicileri) ayrı
 * thread'lerde çalıştırmayı açar. Thread havuzunu Spring Boot otomatik yapılandırır
 * (spring.task.execution.* ayarları).
 */
@Configuration
@EnableAsync
public class AsyncConfig {
}

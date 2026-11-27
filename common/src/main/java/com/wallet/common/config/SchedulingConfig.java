package com.wallet.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * {@code @Scheduled} metotlarını (zamanlanmış job'lar) açar. Bu olmadan @Scheduled sessizce çalışmaz.
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}

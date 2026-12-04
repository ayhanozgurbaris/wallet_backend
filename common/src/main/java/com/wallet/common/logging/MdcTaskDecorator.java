package com.wallet.common.logging;

import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;

import java.util.Map;

/**
 * MDC thread'e bağlıdır: @Async bir metot (ör. event dinleyicisi) başka bir thread'de çalıştığında
 * MDC boş gelir ve correlation ID kaybolur.
 * <p>
 * Bu dekoratör, görevi kuyruğa koyan thread'in MDC'sini kopyalar ve görevi çalıştıran thread'e
 * yükler; görev bitince temizler. Spring Boot, context'teki TaskDecorator bean'ini @Async'in
 * kullandığı thread havuzuna otomatik uygular.
 */
public class MdcTaskDecorator implements TaskDecorator {

    @Override
    public Runnable decorate(Runnable task) {
        Map<String, String> callerContext = MDC.getCopyOfContextMap(); // istek thread'inde çalışır
        return () -> {                                                   // havuz thread'inde çalışır
            Map<String, String> previous = MDC.getCopyOfContextMap();
            if (callerContext != null) {
                MDC.setContextMap(callerContext);
            } else {
                MDC.clear();
            }
            try {
                task.run();
            } finally {
                if (previous != null) {
                    MDC.setContextMap(previous);
                } else {
                    MDC.clear();
                }
            }
        };
    }
}

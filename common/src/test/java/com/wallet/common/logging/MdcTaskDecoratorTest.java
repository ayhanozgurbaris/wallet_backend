package com.wallet.common.logging;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class MdcTaskDecoratorTest {

    private final ExecutorService otherThread = Executors.newSingleThreadExecutor();

    @AfterEach
    void tearDown() {
        MDC.clear();
        otherThread.shutdownNow();
    }

    @Test
    void withoutDecoratorMdcIsLostInAnotherThread() throws Exception {
        MDC.put(CorrelationId.MDC_KEY, "abc-123");

        String seen = CompletableFuture.supplyAsync(() -> MDC.get(CorrelationId.MDC_KEY), otherThread)
                .get(5, TimeUnit.SECONDS);

        assertThat(seen).isNull(); // problem: başka thread MDC'yi göremez
    }

    @Test
    void decoratorCopiesMdcToTheWorkerThreadAndCleansUp() throws Exception {
        MDC.put(CorrelationId.MDC_KEY, "abc-123");
        String[] seen = new String[1];

        Runnable decorated = new MdcTaskDecorator().decorate(() -> seen[0] = MDC.get(CorrelationId.MDC_KEY));
        otherThread.submit(decorated).get(5, TimeUnit.SECONDS);

        assertThat(seen[0]).isEqualTo("abc-123");
        // Görev bittikten sonra havuz thread'inde ID kalmamalı (bir sonraki göreve sızmasın).
        String leftover = CompletableFuture.supplyAsync(() -> MDC.get(CorrelationId.MDC_KEY), otherThread)
                .get(5, TimeUnit.SECONDS);
        assertThat(leftover).isNull();
    }
}

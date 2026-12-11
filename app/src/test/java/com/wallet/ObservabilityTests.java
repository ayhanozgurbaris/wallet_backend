package com.wallet;

import com.wallet.common.logging.CorrelationId;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class ObservabilityTests {

    private static final String MEHMET_WALLET = "TR33 0006 1000 0000 9876 5432 10";

    @Autowired MockMvc mockMvc;
    @Autowired MeterRegistry registry;

    @Test
    void generatesCorrelationIdWhenClientSendsNone() throws Exception {
        mockMvc.perform(get("/api/wallet"))
                .andExpect(status().isOk())
                .andExpect(header().string(CorrelationId.HEADER, org.hamcrest.Matchers.matchesPattern("[0-9a-f-]{36}")));
    }

    @Test
    void reusesCorrelationIdSentByClient() throws Exception {
        mockMvc.perform(get("/api/wallet").header(CorrelationId.HEADER, "istemci-42"))
                .andExpect(header().string(CorrelationId.HEADER, "istemci-42"));
    }

    @Test
    void replacesUnsafeCorrelationIdFromClient() throws Exception {
        // Satır sonu içeren değer loglara sahte satır ekleyebilirdi (log injection); kabul edilmez.
        mockMvc.perform(get("/api/wallet").header(CorrelationId.HEADER, "kötü\nINFO sahte-log"))
                .andExpect(header().string(CorrelationId.HEADER, org.hamcrest.Matchers.matchesPattern("[0-9a-f-]{36}")));
    }

    @Test
    @Transactional
    void countsTransfersByOutcome() throws Exception {
        double successBefore = count("success");
        double insufficientBefore = count("INSUFFICIENT_BALANCE");

        transfer("10.00").andExpect(status().isOk());
        transfer("999999.00").andExpect(status().isUnprocessableEntity());

        assertThat(count("success")).isEqualTo(successBefore + 1);
        assertThat(count("INSUFFICIENT_BALANCE")).isEqualTo(insufficientBefore + 1);
    }

    @Test
    void reconciliationPublishesMismatchGauge() throws Exception {
        mockMvc.perform(post("/api/admin/reconciliation")).andExpect(status().isOk());

        assertThat(registry.get("wallet.reconciliation.mismatches").gauge().value()).isZero();
        assertThat(registry.get("wallet.reconciliation.runs").counter().count()).isPositive();
    }

    private org.springframework.test.web.servlet.ResultActions transfer(String amount) throws Exception {
        return mockMvc.perform(post("/api/wallet/transfers").contentType(MediaType.APPLICATION_JSON)
                .header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .content("{\"toWalletNumber\": \"%s\", \"amount\": %s}".formatted(MEHMET_WALLET, amount)));
    }

    private double count(String outcome) {
        Counter counter = registry.find("wallet.transfers").tag("outcome", outcome).counter();
        return counter == null ? 0 : counter.count();
    }
}

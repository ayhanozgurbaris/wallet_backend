package com.wallet;

import com.wallet.wallet.internal.dto.ReconciliationReport;
import com.wallet.wallet.internal.service.ReconciliationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Mutabakatın tutarsızlıkları yakaladığını, veriyi BİLEREK bozarak test eder.
 * Testler @Transactional: bozulan veri test sonunda geri alınır.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Transactional
class ReconciliationTests {

    @Autowired ReconciliationService reconciliationService;
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mockMvc;

    @Test
    void cleanDataIsConsistent() {
        ReconciliationReport report = reconciliationService.reconcile();

        assertThat(report.consistent()).isTrue();
        assertThat(report.walletsChecked()).isGreaterThanOrEqualTo(2);
    }

    @Test
    void detectsBalanceChangedWithoutLedgerEntry() {
        // Biri bakiyeyi doğrudan veritabanında artırdı, ledger'a kayıt yazmadı.
        jdbc.update("update wallet.wallets set balance = balance + 100 where user_id = 1");

        ReconciliationReport report = reconciliationService.reconcile();

        assertThat(report.consistent()).isFalse();
        assertThat(report.balanceMismatches()).singleElement().satisfies(m -> {
            assertThat(m.storedBalance()).isEqualByComparingTo("14950.75");
            assertThat(m.ledgerBalance()).isEqualByComparingTo("14850.75");
            assertThat(m.difference()).isEqualByComparingTo("100");
        });
    }

    @Test
    void detectsTransferWithMissingLeg() {
        // Bir bug transferin sadece gönderen bacağını yazdı: para gönderildi ama kimseye ulaşmadı.
        UUID transferId = UUID.randomUUID();
        jdbc.update("""
                insert into wallet.wallet_transactions (wallet_id, transfer_id, type, amount, balance_after)
                select id, ?, 'TRANSFER_OUT', -50, balance - 50 from wallet.wallets where user_id = 1
                """, transferId);
        jdbc.update("update wallet.wallets set balance = balance - 50 where user_id = 1");

        ReconciliationReport report = reconciliationService.reconcile();

        // Bakiye ile ledger kendi içinde tutarlı (ikisi de -50), bu yüzden 1. kontrol bunu GÖREMEZ.
        // Sadece 2. kontrol (transfer bacakları) yakalar. İki kontrolün neden gerektiğini gösteriyor.
        assertThat(report.balanceMismatches()).isEmpty();
        assertThat(report.transferMismatches()).singleElement().satisfies(m -> {
            assertThat(m.transferId()).isEqualTo(transferId);
            assertThat(m.legCount()).isEqualTo(1L);
            assertThat(m.legSum()).isEqualByComparingTo("-50");
        });
    }

    @Test
    void endpointReturnsReport() throws Exception {
        jdbc.update("update wallet.wallets set balance = balance - 1 where user_id = 2");

        mockMvc.perform(post("/api/admin/reconciliation"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Tutarsızlık bulundu"))
                .andExpect(jsonPath("$.data.consistent").value(false))
                .andExpect(jsonPath("$.data.balanceMismatches[0].difference").value(-1));
    }
}

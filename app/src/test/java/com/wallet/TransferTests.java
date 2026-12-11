package com.wallet;

import com.wallet.common.exception.BusinessException;
import com.wallet.wallet.internal.service.WalletService;
import com.wallet.wallet.internal.dto.TransferRequest;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class TransferTests {

    // Demo veriler: Ahmet (id=1) 14850.75 TRY → Mehmet (id=2) 1000.00 TRY
    private static final String MEHMET_WALLET = "TR33 0006 1000 0000 9876 5432 10";
    private static final String AHMET_WALLET = "TR92 0006 1000 0000 1234 5678 90";

    @Autowired MockMvc mockMvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired WalletService walletService;
    @Autowired EntityManager entityManager;

    /** Testlerin birbirini etkilememesi için bakiyeleri açılış durumuna döndürür. */
    @AfterEach
    void resetToOpeningBalances() {
        jdbc.update("delete from wallet.transfer_idempotency_keys");
        jdbc.update("delete from wallet.wallet_transactions where type <> 'OPENING'");
        jdbc.update("""
                update wallet.wallets w set balance =
                  (select t.amount from wallet.wallet_transactions t where t.wallet_id = w.id and t.type = 'OPENING')
                """);
    }

    @Test
    @Transactional
    void successfulTransferMovesMoneyAndWritesTwoLedgerRows() throws Exception {
        transfer(MEHMET_WALLET, "250.25", "Kira payı")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.balanceAfter").value(14600.50));

        // Test @Transactional olduğu için servis metodu bitince commit OLMADI; Hibernate'in
        // biriktirdiği UPDATE/INSERT'ler henüz veritabanına gönderilmedi. JDBC ile doğrudan
        // okumadan önce flush ile gönderiyoruz (commit değil, test sonunda yine rollback olur).
        entityManager.flush();

        assertThat(balanceOfUser(1)).isEqualByComparingTo("14600.50");
        assertThat(balanceOfUser(2)).isEqualByComparingTo("1250.25");

        // İki bacak aynı transfer_id ile, biri negatif biri pozitif.
        List<BigDecimal> legs = jdbc.queryForList(
                "select amount from wallet.wallet_transactions where transfer_id is not null order by amount",
                BigDecimal.class);
        assertThat(legs).usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("-250.25"), new BigDecimal("250.25"));
        assertLedgerMatchesBalances();
    }

    @Test
    @Transactional
    void rejectsInsufficientBalanceAndChangesNothing() throws Exception {
        transfer(MEHMET_WALLET, "20000.00", null)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_BALANCE"));

        assertThat(balanceOfUser(1)).isEqualByComparingTo("14850.75");
        assertThat(balanceOfUser(2)).isEqualByComparingTo("1000.00");
    }

    @Test
    @Transactional
    void rejectsTransferToOwnWallet() throws Exception {
        transfer(AHMET_WALLET, "10.00", null)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("SAME_WALLET_TRANSFER"));
    }

    @Test
    @Transactional
    void rejectsUnknownReceiver() throws Exception {
        transfer("TR00 YOK", "10.00", null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RECEIVER_WALLET_NOT_FOUND"));
    }

    @Test
    void validatesRequestBeforeReachingService() throws Exception {
        transfer("", "0", null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.data.toWalletNumber").exists())
                .andExpect(jsonPath("$.data.amount").exists());

        transfer(MEHMET_WALLET, "1.005", null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.amount").value("Tutar en fazla 2 ondalık basamak içerebilir"));
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        mockMvc.perform(post("/api/wallet/transfers").contentType(MediaType.APPLICATION_JSON).content("{ bozuk"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    /**
     * Eşzamanlılık testi: 20 istek AYNI ANDA Ahmet'in cüzdanından 1000 TL göndermeye çalışır.
     * Bakiye 14850.75 olduğu için tam olarak 14 tanesi başarılı olmalı, 6 tanesi reddedilmeli.
     * <p>
     * Satır kilidi (select ... for update) olmasaydı birden fazla istek aynı bakiyeyi okuyup
     * birbirinin güncellemesini ezerdi ("lost update"): daha fazla transfer geçer, bakiye yanlış kalırdı.
     * <p>
     * Bu test @Transactional DEĞİL: her thread kendi gerçek transaction'ını açıp commit eder.
     */
    @Test
    void concurrentTransfersNeverOverdrawOrLoseUpdates() throws Exception {
        int requests = 20;
        CountDownLatch startGate = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(requests);
        List<Future<Boolean>> results = new ArrayList<>();

        for (int i = 0; i < requests; i++) {
            results.add(pool.submit(() -> {
                startGate.await(); // tüm thread'ler hazır olana kadar bekle, sonra aynı anda başla
                try {
                    walletService.transfer(UUID.randomUUID().toString(), new TransferRequest(MEHMET_WALLET, new BigDecimal("1000.00"), null));
                    return true;
                } catch (BusinessException e) {
                    assertThat(e.getCode()).isEqualTo("INSUFFICIENT_BALANCE");
                    return false;
                }
            }));
        }
        startGate.countDown();

        int succeeded = 0;
        for (Future<Boolean> result : results) {
            if (result.get()) succeeded++;
        }
        pool.shutdown();

        assertThat(succeeded).isEqualTo(14);
        assertThat(balanceOfUser(1)).isEqualByComparingTo("850.75");
        assertThat(balanceOfUser(2)).isEqualByComparingTo("15000.00");
        assertLedgerMatchesBalances();
    }

    private ResultActions transfer(String toWalletNumber, String amount, String description) throws Exception {
        String body = """
                {"toWalletNumber": "%s", "amount": %s%s}
                """.formatted(toWalletNumber, amount,
                description == null ? "" : ", \"description\": \"%s\"".formatted(description));
        return mockMvc.perform(post("/api/wallet/transfers")
                .header("Idempotency-Key", UUID.randomUUID().toString()) // her istek yeni bir transfer
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private BigDecimal balanceOfUser(long userId) {
        return jdbc.queryForObject("select balance from wallet.wallets where user_id = ?", BigDecimal.class, userId);
    }

    /** Ledger kuralı: her cüzdanın bakiyesi = hareketlerinin toplamı. */
    private void assertLedgerMatchesBalances() {
        Integer mismatches = jdbc.queryForObject("""
                select count(*) from wallet.wallets w
                where w.balance <> (select sum(t.amount) from wallet.wallet_transactions t where t.wallet_id = w.id)
                """, Integer.class);
        assertThat(mismatches).isZero();
    }
}

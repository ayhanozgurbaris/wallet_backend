package com.wallet;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class WalletModuleTests {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void walletDataComesFromWalletTableAndNameFromUserModule() throws Exception {
        mockMvc.perform(get("/api/wallet"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userName").value("Ahmet Yılmaz"))     // user modülünden
                .andExpect(jsonPath("$.balance").value(14850.75))            // wallet.wallets tablosundan
                .andExpect(jsonPath("$.currency").value("TRY"));
    }

    @Test
    @Transactional // test sonunda geri alınır
    void returnsNotFoundWhenUserHasNoWallet() throws Exception {
        jdbc.update("update wallet.wallets set user_id = 999 where user_id = 1");

        mockMvc.perform(get("/api/wallet"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("WALLET_NOT_FOUND"));
    }

    /**
     * Mimari kural: Bir şemadaki tablo başka bir şemadaki tabloya foreign key veremez.
     * Modüller (ileride servisler) ayrı veritabanlarına taşınabilmeli.
     */
    @Test
    void noForeignKeysAcrossModuleSchemas() {
        Integer crossSchemaForeignKeys = jdbc.queryForObject("""
                select count(*) from information_schema.referential_constraints
                where constraint_schema <> unique_constraint_schema
                """, Integer.class);

        assertThat(crossSchemaForeignKeys).isZero();
    }
}

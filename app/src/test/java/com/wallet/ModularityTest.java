package com.wallet;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/**
 * Modül sınırlarının bekçisi. Şunlardan biri olursa build kırılır:
 * - bir modül başka bir modülün internal paketine erişirse,
 * - modüller arasında döngüsel bağımlılık oluşursa,
 * - package-info'daki allowedDependencies dışına çıkılırsa.
 */
class ModularityTest {

    private final ApplicationModules modules = ApplicationModules.of(WalletApplication.class);

    @Test
    void verifiesModuleBoundaries() {
        modules.verify();
    }

    @Test
    void writesModuleDocumentation() {
        // target/spring-modulith-docs altına modül diyagramları (PlantUML) üretir.
        new Documenter(modules).writeDocumentation();
    }
}

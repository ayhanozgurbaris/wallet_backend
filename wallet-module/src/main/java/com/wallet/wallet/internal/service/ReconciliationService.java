package com.wallet.wallet.internal.service;

import com.wallet.wallet.internal.dto.ReconciliationReport;

/**
 * Mutabakat (reconciliation): Ledger kurallarının gerçekten sağlandığını veritabanı üzerinde doğrular.
 * <p>
 * Kod doğru yazılmış olsa bile tutarsızlık oluşabilir: biri veritabanını elle güncelleyebilir,
 * bir bug bakiyeyi güncelleyip ledger satırını yazmayı unutabilir, yarım kalmış bir veri taşıması olabilir.
 * Mutabakat bu durumları "müşteri şikayet etmeden önce" yakalamak içindir. Hiçbir veriyi DÜZELTMEZ,
 * sadece raporlar; düzeltme, nedeni anlaşıldıktan sonra yeni bir ledger kaydıyla yapılır.
 * Implementasyon: {@link com.wallet.wallet.internal.service.impl.ReconciliationServiceImpl}.
 */
public interface ReconciliationService {

    /**
     * Tüm cüzdanları kontrol eder:
     * <ol>
     *   <li>Her cüzdanın bakiyesi = hareketlerinin toplamı</li>
     *   <li>Her transferin tam iki bacağı var ve toplamları 0</li>
     * </ol>
     * Tutarsızlık bulunursa ERROR seviyesinde loglar.
     */
    ReconciliationReport reconcile();
}

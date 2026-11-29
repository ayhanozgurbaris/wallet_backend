package com.wallet.common.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Her HTTP isteğinin en başında çalışır: correlation ID'yi belirler, MDC'ye koyar,
 * yanıt başlığına yazar ve istek bitince MDC'yi temizler.
 * <p>
 * Mikroservis aşamasında bu başlık servisler arası çağrılarda da taşınacak; böylece
 * bir transferin birden fazla servisteki logları aynı ID ile bulunabilecek.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE) // diğer filtrelerden önce, ki onların logları da ID'yi taşısın
public class CorrelationIdFilter extends OncePerRequestFilter {

    // İstemciden gelen değer log'a yazılacağı için sınırlandırılır (log injection'a karşı).
    private static final Pattern SAFE_VALUE = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String incoming = request.getHeader(CorrelationId.HEADER);
        String correlationId = incoming != null && SAFE_VALUE.matcher(incoming).matches()
                ? incoming
                : UUID.randomUUID().toString();

        MDC.put(CorrelationId.MDC_KEY, correlationId);
        response.setHeader(CorrelationId.HEADER, correlationId);
        try {
            chain.doFilter(request, response);
        } finally {
            // Thread'ler havuzdan tekrar kullanılır. Temizlenmezse bir sonraki istek
            // bu isteğin ID'siyle loglanırdı.
            MDC.remove(CorrelationId.MDC_KEY);
        }
    }
}

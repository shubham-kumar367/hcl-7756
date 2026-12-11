package com.medidesk.scheduling.config;

import com.medidesk.common.constants.Headers;
import feign.RequestTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import static org.junit.jupiter.api.Assertions.*;

class FeignConfigTest {

    private final FeignConfig feignConfig = new FeignConfig();

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void internalHeadersInterceptor_propagatesInternalTokenAndCorrelationId() {
        MDC.put(Headers.CORRELATION_ID_MDC_KEY, "corr-feign-123");
        RequestTemplate template = new RequestTemplate();

        feignConfig.internalHeadersInterceptor("secret-internal").apply(template);

        assertTrue(template.headers().get(Headers.INTERNAL_TOKEN_HEADER).contains("secret-internal"));
        assertTrue(template.headers().get(Headers.CORRELATION_ID_HEADER).contains("corr-feign-123"));
    }
}

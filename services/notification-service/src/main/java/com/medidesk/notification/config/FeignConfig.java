package com.medidesk.notification.config;

import com.medidesk.common.constants.Headers;
import feign.RequestInterceptor;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableFeignClients(basePackages = "com.medidesk.notification.client")
public class FeignConfig {

    @Bean
    public RequestInterceptor internalHeadersInterceptor(@Value("${medidesk.internal.token}") String internalToken) {
        return template -> {
            template.header(Headers.INTERNAL_TOKEN_HEADER, internalToken);
            String correlationId = MDC.get(Headers.CORRELATION_ID_MDC_KEY);
            if (correlationId != null && !correlationId.isBlank()) {
                template.header(Headers.CORRELATION_ID_HEADER, correlationId);
            }
        };
    }
}

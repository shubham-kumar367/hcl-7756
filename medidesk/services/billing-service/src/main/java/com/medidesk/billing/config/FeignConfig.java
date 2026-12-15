package com.medidesk.billing.config;

import com.medidesk.billing.exception.ResourceNotFoundException;
import com.medidesk.common.constants.Headers;
import feign.RequestInterceptor;
import feign.codec.ErrorDecoder;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableFeignClients(basePackages = "com.medidesk.billing.client")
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

    @Bean
    public ErrorDecoder feignErrorDecoder() {
        ErrorDecoder defaultDecoder = new ErrorDecoder.Default();
        return (methodKey, response) -> {
            if (response.status() == 404) {
                return new ResourceNotFoundException("Profile not found in Auth Service");
            }
            return defaultDecoder.decode(methodKey, response);
        };
    }
}

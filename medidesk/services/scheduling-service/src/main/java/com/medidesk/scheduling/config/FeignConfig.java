package com.medidesk.scheduling.config;

import com.medidesk.common.constants.Headers;
import com.medidesk.scheduling.exception.ResourceNotFoundException;
import feign.RequestInterceptor;
import feign.codec.ErrorDecoder;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableFeignClients(basePackages = "com.medidesk.scheduling.client")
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
                return new ResourceNotFoundException("Requested doctor or patient was not found");
            }
            return defaultDecoder.decode(methodKey, response);
        };
    }
}

package com.medidesk.gateway.filter;

import com.medidesk.common.constants.Headers;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class CorrelationIdFilterTest {

    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    @Test
    void generatesCorrelationIdWhenMissing() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/doctors").build());
        AtomicReference<ServerWebExchange> captured = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            captured.set(ex);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        String reqHeader = captured.get().getRequest().getHeaders().getFirst(Headers.CORRELATION_ID_HEADER);
        String respHeader = captured.get().getResponse().getHeaders().getFirst(Headers.CORRELATION_ID_HEADER);
        assertNotNull(reqHeader);
        assertFalse(reqHeader.isBlank());
        assertEquals(reqHeader, respHeader);
    }

    @Test
    void preservesExistingCorrelationId() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/doctors")
                        .header(Headers.CORRELATION_ID_HEADER, "my-trace-id")
                        .build());
        AtomicReference<ServerWebExchange> captured = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            captured.set(ex);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertEquals("my-trace-id", captured.get().getRequest().getHeaders().getFirst(Headers.CORRELATION_ID_HEADER));
        assertEquals("my-trace-id", captured.get().getResponse().getHeaders().getFirst(Headers.CORRELATION_ID_HEADER));
    }
}

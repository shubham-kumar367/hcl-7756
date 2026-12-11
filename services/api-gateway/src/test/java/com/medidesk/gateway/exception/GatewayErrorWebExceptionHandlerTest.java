package com.medidesk.gateway.exception;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.medidesk.common.constants.Headers;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ResponseStatusException;

import java.net.ConnectException;

import static org.junit.jupiter.api.Assertions.*;

class GatewayErrorWebExceptionHandlerTest {

    private final GatewayErrorWebExceptionHandler handler = new GatewayErrorWebExceptionHandler(
            new ObjectMapper().registerModule(new JavaTimeModule())
    );

    @Test
    void connectException_returns503WithStandardErrorJson() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/appointments")
                        .header(Headers.CORRELATION_ID_HEADER, "corr-503")
                        .build());

        handler.handle(exchange, new RuntimeException("Wrapped", new ConnectException("Connection refused"))).block();

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exchange.getResponse().getStatusCode());
        String body = exchange.getResponse().getBodyAsString().block();
        assertNotNull(body);
        assertTrue(body.contains("\"status\":503"));
        assertTrue(body.contains("\"correlationId\":\"corr-503\""));
        assertTrue(body.contains("\"path\":\"/api/appointments\""));
    }

    @Test
    void responseStatusNotFound_returns404WithStandardErrorJson() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/unknown")
                        .header(Headers.CORRELATION_ID_HEADER, "corr-404")
                        .build());

        handler.handle(exchange, new ResponseStatusException(HttpStatus.NOT_FOUND, "No route")).block();

        assertEquals(HttpStatus.NOT_FOUND, exchange.getResponse().getStatusCode());
        String body = exchange.getResponse().getBodyAsString().block();
        assertNotNull(body);
        assertTrue(body.contains("\"status\":404"));
        assertTrue(body.contains("\"correlationId\":\"corr-404\""));
    }
}

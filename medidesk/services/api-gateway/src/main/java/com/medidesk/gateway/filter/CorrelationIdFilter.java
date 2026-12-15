package com.medidesk.gateway.filter;

import com.medidesk.common.constants.Headers;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

@Component
public class CorrelationIdFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(CorrelationIdFilter.class);

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        long startNs = System.nanoTime();
        String existing = exchange.getRequest().getHeaders().getFirst(Headers.CORRELATION_ID_HEADER);
        String correlationId = (existing == null || existing.isBlank())
                ? UUID.randomUUID().toString()
                : existing;

        ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
                .header(Headers.CORRELATION_ID_HEADER, correlationId)
                .build();

        ServerWebExchange mutatedExchange = exchange.mutate().request(mutatedRequest).build();
        mutatedExchange.getResponse().getHeaders().set(Headers.CORRELATION_ID_HEADER, correlationId);

        String method = mutatedRequest.getMethod().name();
        String path = mutatedRequest.getURI().getPath();

        return chain.filter(mutatedExchange).doFinally(signal -> {
            long durationMs = (System.nanoTime() - startNs) / 1_000_000L;
            var status = mutatedExchange.getResponse().getStatusCode();
            log.info("corr={} method={} path={} status={} durationMs={}",
                    correlationId, method, path, status != null ? status.value() : 0, durationMs);
        });
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}

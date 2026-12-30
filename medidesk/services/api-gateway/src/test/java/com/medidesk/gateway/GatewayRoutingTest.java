package com.medidesk.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayRoutingTest {

    @Autowired
    private RouteLocator routeLocator;

    @Test
    void doctorRatingAndFeedbackRoutesResolveToSchedulingServiceBeforeAuthDoctorsRoute() {
        List<Route> routes = routeLocator.getRoutes().collectList().block();
        assertNotNull(routes);

        assertEquals("scheduling-service-feedback", resolveRouteId(routes, "/api/doctors/ratings?doctorIds=1,2,3"));
        assertEquals("scheduling-service-feedback", resolveRouteId(routes, "/api/doctors/1/rating"));
        assertEquals("scheduling-service-feedback", resolveRouteId(routes, "/api/doctors/1/feedback"));
        assertEquals("scheduling-service-feedback", resolveRouteId(routes, "/api/feedback/5/visibility"));
        assertEquals("scheduling-service-feedback", resolveRouteId(routes, "/api/admin/feedback"));
        assertEquals("scheduling-service-feedback", resolveRouteId(routes, "/api/admin/feedback/summary"));

        assertEquals("auth-service-doctors", resolveRouteId(routes, "/api/doctors"));
        assertEquals("auth-service-doctors", resolveRouteId(routes, "/api/doctors/1"));
        assertEquals("auth-service-auth-users-admin", resolveRouteId(routes, "/api/admin/users"));
    }

    private String resolveRouteId(List<Route> routes, String uri) {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get(uri).build());
        return routes.stream()
                .filter(route -> Boolean.TRUE.equals(Mono.from(route.getPredicate().apply(exchange)).block()))
                .map(Route::getId)
                .findFirst()
                .orElse(null);
    }
}

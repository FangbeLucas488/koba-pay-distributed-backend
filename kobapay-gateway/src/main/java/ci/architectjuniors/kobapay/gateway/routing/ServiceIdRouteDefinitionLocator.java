package ci.architectjuniors.kobapay.gateway.routing;

import java.net.URI;
import java.util.List;
import java.util.Locale;

import org.springframework.cloud.client.discovery.ReactiveDiscoveryClient;
import org.springframework.cloud.gateway.filter.FilterDefinition;
import org.springframework.cloud.gateway.handler.predicate.PredicateDefinition;
import org.springframework.cloud.gateway.route.RouteDefinition;
import org.springframework.cloud.gateway.route.RouteDefinitionLocator;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

/**
 * Builds the gateway routes from the Eureka registry, using the service id as the path prefix.
 *
 * <p>For every registered service, a route {@code Path=/<service-id>/**} to {@code lb://<service-id>} is created,
 * and the prefix is stripped before the request is forwarded. Example:
 * {@code /user-wallet-service/api/v1/auth/login} is sent to {@code user-wallet-service} as
 * {@code /api/v1/auth/login}. Two services can therefore expose the same endpoint without any conflict.
 *
 * <p>The routes are rebuilt each time the registry changes, so a service that starts or stops is taken into
 * account without restarting the gateway.
 */

@Component
@RequiredArgsConstructor
public class ServiceIdRouteDefinitionLocator implements RouteDefinitionLocator {

    // Public API version, owned by the gateway only
    private static final String API_PREFIX = "/api/v1";
    // Segments to remove before forwarding: "api", "v1" and the service id
    private static final int SEGMENTS_TO_STRIP = 3;

    private final ReactiveDiscoveryClient discoveryClient;

    @Override
    public Flux<RouteDefinition> getRouteDefinitions() {
        return discoveryClient.getServices().map(this::toRouteDefinition);
    }

    private RouteDefinition toRouteDefinition(String serviceId) {
        String prefix = API_PREFIX + "/" + serviceId.toLowerCase(Locale.ROOT);

        RouteDefinition route = new RouteDefinition();
        route.setId(serviceId);
        route.setUri(URI.create("lb://" + serviceId));
        route.setPredicates(List.of(new PredicateDefinition("Path=" + prefix + "/**")));
        route.setFilters(List.of(new FilterDefinition("StripPrefix=" + SEGMENTS_TO_STRIP)));
        return route;
    }
}
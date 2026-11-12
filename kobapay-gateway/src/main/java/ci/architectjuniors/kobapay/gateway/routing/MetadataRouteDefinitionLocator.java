package ci.architectjuniors.kobapay.gateway.routing;

import java.net.URI;
import java.util.List;

import org.springframework.cloud.client.discovery.ReactiveDiscoveryClient;
import org.springframework.cloud.gateway.handler.predicate.PredicateDefinition;
import org.springframework.cloud.gateway.route.RouteDefinition;
import org.springframework.cloud.gateway.route.RouteDefinitionLocator;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

/**
 * Builds the gateway routes from the Eureka registry, so no route is written in application.yaml.
 *
 * <p>Each service declares the public paths it owns in its Eureka metadata ({@value #PATHS_METADATA_KEY}, a comma
 * separated list such as {@code /api/v1/auth/**,/api/v1/users/**}). For every registered service that declares
 * paths, a route {@code Path=<paths>} to {@code lb://<service id>} is created: the request is load-balanced over
 * the live instances of that service. Services without this metadata are not exposed.
 *
 * <p>The routes are rebuilt each time the registry changes (heartbeat refresh of the gateway), so a service that
 * starts or stops is taken into account without restarting the gateway.
 */
@Component
@RequiredArgsConstructor
public class MetadataRouteDefinitionLocator implements RouteDefinitionLocator {
    public static final String PATHS_METADATA_KEY = "gateway-paths";

    private final ReactiveDiscoveryClient discoveryClient;

    @Override
    public Flux<RouteDefinition> getRouteDefinitions() {
        return discoveryClient.getServices()
                .flatMap(serviceId -> discoveryClient.getInstances(serviceId)
                        .mapNotNull(instance -> instance.getMetadata().get(PATHS_METADATA_KEY))
                        .filter(paths -> !paths.isBlank())
                        .next()
                        .map(paths -> toRouteDefinition(serviceId, paths)));
    }

    private RouteDefinition toRouteDefinition(String serviceId, String paths) {
        RouteDefinition route = new RouteDefinition();
        route.setId(serviceId);
        route.setUri(URI.create("lb://" + serviceId));
        route.setPredicates(List.of(new PredicateDefinition("Path=" + paths.trim())));
        return route;
    }
}

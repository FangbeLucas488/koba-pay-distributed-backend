package ci.architectjuniors.kobapay.gateway.filter;

import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * Gives every request an id ({@code X-Request-Id}), forwards it to the service and returns it to the caller, then
 * logs one access line. It runs before Spring Security, so rejected requests (401, 403) are logged too.
 * A client-supplied id is kept only if it is short and harmless; otherwise a new one is generated.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdWebFilter implements WebFilter {

    public static final String REQUEST_ID_HEADER = "X-Request-Id";

    private static final Pattern ACCEPTABLE_REQUEST_ID = Pattern.compile("[A-Za-z0-9-]{1,64}");

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String requestId = resolveRequestId(exchange.getRequest());
        ServerHttpRequest requestWithId = exchange.getRequest().mutate().header(REQUEST_ID_HEADER, requestId).build();
        exchange.getResponse().getHeaders().set(REQUEST_ID_HEADER, requestId);

        long startNanos = System.nanoTime();
        return chain.filter(exchange.mutate().request(requestWithId).build())
                .doFinally(signal -> {
                    HttpStatusCode status = exchange.getResponse().getStatusCode();
                    log.info("{} {} -> {} in {} ms [{}]", exchange.getRequest().getMethod(),
                            exchange.getRequest().getPath().value(),
                            status == null ? "n/a" : status.value(),
                            (System.nanoTime() - startNanos) / 1_000_000, requestId);
                });
    }

    private static String resolveRequestId(ServerHttpRequest request) {
        String supplied = request.getHeaders().getFirst(REQUEST_ID_HEADER);
        if (supplied != null && ACCEPTABLE_REQUEST_ID.matcher(supplied).matches()) {
            return supplied;
        }
        return UUID.randomUUID().toString();
    }
}

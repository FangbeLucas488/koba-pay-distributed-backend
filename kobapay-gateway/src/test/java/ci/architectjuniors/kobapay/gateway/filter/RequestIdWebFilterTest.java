package ci.architectjuniors.kobapay.gateway.filter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilterChain;

import reactor.core.publisher.Mono;

class RequestIdWebFilterTest {

    private final RequestIdWebFilter filter = new RequestIdWebFilter();

    private String forwardedRequestId(String suppliedId, MockServerWebExchange[] original) {
        MockServerHttpRequest.BaseBuilder<?> request = MockServerHttpRequest.get("/api/v1/users");
        if (suppliedId != null) {
            request.header(RequestIdWebFilter.REQUEST_ID_HEADER, suppliedId);
        }
        original[0] = MockServerWebExchange.from(request);
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        WebFilterChain chain = exchange -> {
            forwarded.set(exchange);
            return Mono.empty();
        };
        filter.filter(original[0], chain).block();
        return forwarded.get().getRequest().getHeaders().getFirst(RequestIdWebFilter.REQUEST_ID_HEADER);
    }

    @Test
    void keepsAHarmlessClientRequestId_andReturnsItToTheClient() {
        MockServerWebExchange[] original = new MockServerWebExchange[1];

        String forwarded = forwardedRequestId("trace-123", original);

        assertThat(forwarded).isEqualTo("trace-123");
        assertThat(original[0].getResponse().getHeaders().getFirst(RequestIdWebFilter.REQUEST_ID_HEADER))
                .isEqualTo("trace-123");
    }

    @Test
    void replacesAMissingOrSuspiciousRequestId() {
        MockServerWebExchange[] original = new MockServerWebExchange[1];

        assertThat(forwardedRequestId(null, original)).hasSize(36); // generated UUID
        assertThat(forwardedRequestId("bad id\nwith newline", original)).isNotEqualTo("bad id\nwith newline");
    }
}

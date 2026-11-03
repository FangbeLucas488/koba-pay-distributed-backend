package ci.architectjuniors.kobapay.userwallet.service.auth;

import java.io.IOException;
import java.util.List;

import ci.architectjuniors.kobapay.userwallet.configuration.InternalSecurityConfig;
import ci.architectjuniors.kobapay.userwallet.configuration.ServiceTokenGuard;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Authenticates a service-to-service request from its {@code Authorization: Bearer <jwt>} header.
 * Deliberately not a Spring bean: it is created by {@link InternalSecurityConfig} and only runs in
 * the internal filter chain, never on user routes.
 */
public class ServiceTokenFilter extends OncePerRequestFilter {

    private static final String PREFIX = "Bearer ";

    private final ServiceTokenGuard guard;

    public ServiceTokenFilter(ServiceTokenGuard guard) {
        this.guard = guard;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(PREFIX)) {
            guard.parse(header.substring(PREFIX.length())).ifPresent(call -> {
                var auth = new UsernamePasswordAuthenticationToken(call, null,
                        List.of(new SimpleGrantedAuthority("ROLE_SERVICE")));
                SecurityContextHolder.getContext().setAuthentication(auth);
            });
        }
        chain.doFilter(request, response);
    }
}

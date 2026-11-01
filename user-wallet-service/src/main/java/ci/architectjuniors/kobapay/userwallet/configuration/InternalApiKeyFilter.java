package ci.architectjuniors.kobapay.userwallet.configuration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Authenticates service-to-service requests under {@code /internal/**}.
 *
 * <ul>
 *   <li>The filter applies only to {@code /internal/}; the key never grants access to the public API.</li>
 *   <li>If {@code app.internal.api-key} is blank, internal requests are rejected (fail closed).</li>
 * </ul>
 */
public class InternalApiKeyFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Internal-Api-Key";
    private static final String INTERNAL_PATH = "/internal/";

    private final byte[] expectedKey;

    public InternalApiKeyFilter(String apiKey) {
        this.expectedKey = apiKey == null ? new byte[0] : apiKey.trim().getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (expectedKey.length > 0 && request.getRequestURI().startsWith(INTERNAL_PATH)) {
            String provided = request.getHeader(HEADER);
            // MessageDigest.isEqual uses constant-time comparison to prevent timing leaks.
            if (provided != null
                    && MessageDigest.isEqual(provided.trim().getBytes(StandardCharsets.UTF_8), expectedKey)) {
                var auth = new UsernamePasswordAuthenticationToken("internal-service", null,
                        List.of(new SimpleGrantedAuthority("ROLE_INTERNAL")));
                SecurityContextHolder.getContext().setAuthentication(auth);
            }
        }
        chain.doFilter(request, response);
    }
}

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
 * Authentifie les appels de microservice à microservice sur {@code /internal/**}.
 *
 * <ul>
 *   <li>Le filtre ne s'applique qu'aux URL {@code /internal/}: la clé n'élève jamais les droits sur
 *       l'API publique.</li>
 *   <li>Si {@code app.internal.api-key} est vide, plus aucun appel interne n'est accepté
 *       (l'application échoue "fermée", jamais "ouverte").</li>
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
            // isEqual compare en temps constant : pas de fuite par mesure du temps de réponse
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

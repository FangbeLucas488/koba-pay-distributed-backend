package ci.architectjuniors.kobapay.common.security;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

/**
 * Turns a validated Keycloak access token into a Spring {@code Authentication}.
 *
 * <ul>
 *   <li>the {@code scope} claim becomes authorities {@code SCOPE_<scope>} (e.g. {@code SCOPE_wallet:deposit});
 *       Keycloak only puts a scope in the token if the user holds the role mapped to that scope;</li>
 *   <li>the realm roles ({@code realm_access.roles}) {@code USER} / {@code ADMIN} become {@code ROLE_USER} /
 *       {@code ROLE_ADMIN};</li>
 *   <li>the principal is an {@link AuthUser} (user id from the {@code user_id} claim), so controllers keep
 *       using {@code @AuthenticationPrincipal AuthUser} and {@code principal.id()}.</li>
 * </ul>
 */
public class KeycloakJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    /** Custom claim added by the realm: the KobaPay user id (database id). */
    public static final String USER_ID_CLAIM = "user_id";

    private static final String REALM_ACCESS_CLAIM = "realm_access";
    private static final String ROLES_KEY = "roles";

    private final JwtGrantedAuthoritiesConverter scopeConverter = new JwtGrantedAuthoritiesConverter();

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Set<GrantedAuthority> authorities = new LinkedHashSet<>(scopeConverter.convert(jwt));

        Set<Role> roles = applicationRoles(jwt);
        roles.forEach(role -> authorities.add(new SimpleGrantedAuthority("ROLE_" + role.name())));
        Role mainRole = roles.contains(Role.ADMIN) ? Role.ADMIN : roles.contains(Role.USER) ? Role.USER : null;

        Long userId = readUserId(jwt);
        if (mainRole != null && userId == null) {
            // A human account that exists in Keycloak but has no KobaPay profile behind it.
            throw new InvalidBearerTokenException("The token has no " + USER_ID_CLAIM + " claim");
        }
        return new UsernamePasswordAuthenticationToken(new AuthUser(userId, jwt.getSubject(), mainRole), jwt,
                authorities);
    }

    private static Set<Role> applicationRoles(Jwt jwt) {
        Set<Role> found = new LinkedHashSet<>();
        Map<String, Object> realmAccess = jwt.getClaimAsMap(REALM_ACCESS_CLAIM);
        if (realmAccess != null && realmAccess.get(ROLES_KEY) instanceof Collection<?> names) {
            for (Object name : names) {
                for (Role role : Role.values()) {
                    if (role.name().equals(name)) {
                        found.add(role);
                    }
                }
            }
        }
        return found;
    }

    private static Long readUserId(Jwt jwt) {
        Object raw = jwt.getClaim(USER_ID_CLAIM);
        if (raw instanceof Number number) {
            return number.longValue();
        }
        if (raw instanceof String text && !text.isBlank()) {
            try {
                return Long.parseLong(text.trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

}

package ci.architectjuniors.kobapay.authserver.configuration;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.client.InMemoryRegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;

/**
 * OAuth2 authorization server of KobaPay, using the client credentials grant only: a service
 * authenticates with its client id and secret on {@code POST /oauth2/token} and receives a short-lived
 * RS256 JWT carrying the scopes it may use. The resource servers verify that JWT with the public key
 * published on {@code GET /oauth2/jwks}.
 *
 * <p>There is no end user here (no login page, no authorization code, no OpenID Connect): user
 * accounts and their JWTs stay in user-wallet-service.
 */
@Configuration
@EnableWebSecurity
@EnableConfigurationProperties(AuthServerProperties.class)
public class AuthorizationServerConfig {

    /** Scopes understood by user-wallet-service on its internal routes. */
    static final String SCOPE_WALLET_CREDIT = "wallet:credit";
    static final String SCOPE_WALLET_DEBIT = "wallet:debit";

    /** Protocol endpoints: /oauth2/token, /oauth2/jwks and the metadata endpoint. */
    @Bean
    @Order(1)
    SecurityFilterChain authorizationServerFilterChain(HttpSecurity http) throws Exception {
        http
                .oauth2AuthorizationServer(server -> http.securityMatcher(server.getEndpointsMatcher()))
                .authorizeHttpRequests(a -> a.anyRequest().authenticated());
        return http.build();
    }

    /** Everything else is refused: this application exposes nothing but the protocol endpoints. */
    @Bean
    @Order(2)
    SecurityFilterChain denyEverythingElse(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(a -> a.anyRequest().denyAll());
        return http.build();
    }

    /** Declares that there are no end users, so Spring Boot does not create a default "user" account. */
    @Bean
    UserDetailsService noUsers() {
        return new InMemoryUserDetailsManager();
    }

    /** Client secrets are stored as {@code {bcrypt}...} hashes, in the Spring Security default format. */
    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    /** The only registered client for now: transaction-management-service. */
    @Bean
    RegisteredClientRepository registeredClientRepository(AuthServerProperties properties,
            PasswordEncoder passwordEncoder) {
        RegisteredClient transactionManagement = RegisteredClient.withId(UUID.randomUUID().toString())
                .clientId(properties.transactionClientId())
                .clientSecret(passwordEncoder.encode(properties.transactionClientSecret()))
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
                .scope(SCOPE_WALLET_CREDIT)
                .scope(SCOPE_WALLET_DEBIT)
                .tokenSettings(TokenSettings.builder().accessTokenTimeToLive(properties.accessTokenTtl()).build())
                .build();
        return new InMemoryRegisteredClientRepository(transactionManagement);
    }

    @Bean
    AuthorizationServerSettings authorizationServerSettings(AuthServerProperties properties) {
        return AuthorizationServerSettings.builder().issuer(properties.issuer()).build();
    }

    /** Signing key, loaded from the environment so tokens stay valid across restarts. */
    @Bean
    JWKSource<SecurityContext> jwkSource(AuthServerProperties properties) {
        RSAPrivateCrtKey privateKey = RsaKeys.privateKey(properties.privateKey());
        RSAPublicKey publicKey = RsaKeys.publicKeyOf(privateKey);
        RSAKey rsaKey = new RSAKey.Builder(publicKey)
                .privateKey(privateKey)
                .keyID(keyId(publicKey))
                .build();
        return new ImmutableJWKSet<>(new JWKSet(rsaKey));
    }

    @Bean
    JwtDecoder jwtDecoder(AuthServerProperties properties) {
        // Same key as the signing one: this decoder only serves the server's own protocol endpoints.
        return NimbusJwtDecoder.withPublicKey(RsaKeys.publicKeyOf(RsaKeys.privateKey(properties.privateKey()))).build();
    }

    /** Binds every access token to the resource server it is meant for ({@code aud} claim). */
    @Bean
    OAuth2TokenCustomizer<JwtEncodingContext> audienceCustomizer(AuthServerProperties properties) {
        return context -> {
            if (OAuth2TokenType.ACCESS_TOKEN.equals(context.getTokenType())) {
                context.getClaims().audience(List.of(properties.audience()));
            }
        };
    }

    /** Stable key id (first bytes of the public key digest), so a restart does not rename the key. */
    private static String keyId(RSAPublicKey publicKey) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(publicKey.getEncoded());
            return HexFormat.of().formatHex(digest, 0, 8);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}

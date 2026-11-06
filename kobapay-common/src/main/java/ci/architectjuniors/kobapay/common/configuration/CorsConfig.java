
package ci.architectjuniors.kobapay.common.configuration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Allows the Angular frontend (different origin: localhost:4200) to call the API.
 *
 * Why this is necessary: browsers block JavaScript requests to a different
 * domain or port by default. Before sending a POST request with an Authorization
 * header, the browser first sends a "preflight" (OPTIONS) request to ask the
 * server for permission. This class defines the server's response.
 *
 * Allowed origins are configured through the app.cors.allowed-origins property
 * (comma-separated list), never hardcoded: in production, set the actual
 * frontend URL.
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    private final String[] allowedOrigins;

    public CorsConfig(@Value("${app.cors.allowed-origins:http://localhost:4200}") String[] allowedOrigins) {
        this.allowedOrigins = allowedOrigins;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**") // API only (Swagger is served by the same server and is not affected)
                .allowedOrigins(allowedOrigins) // Never use "*": explicitly list trusted frontends
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("Authorization", "Content-Type", "Accept")
                // By default, the browser hides most response headers from JavaScript.
                // The frontend needs Retry-After to display "try again in 15 minutes" (429 error).
                .exposedHeaders("Retry-After")
                .maxAge(3600); // The browser caches the preflight response for 1 hour (fewer OPTIONS requests)
        // allowCredentials is not enabled: we use a Bearer token, not cookies.
    }
}

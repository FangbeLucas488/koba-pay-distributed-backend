package ci.architectjuniors.kobapay.authserver;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * KobaPay authorization server. It has no business logic and no database: it only hands out signed,
 * short-lived access tokens to the KobaPay services that are registered as OAuth2 clients.
 */
@SpringBootApplication
public class AuthServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthServerApplication.class, args);
    }
}

package ci.architectjuniors.kobapay.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** Single entry point of KobaPay: routes the public API to the services behind it. */
@SpringBootApplication
@ConfigurationPropertiesScan
public class KobaPayGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(KobaPayGatewayApplication.class, args);
    }
}

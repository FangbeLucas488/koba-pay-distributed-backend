package ci.architectjuniors.kobapay.discovery;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

/** Service registry of KobaPay: every service registers here and the gateway reads the registry to route. */
@SpringBootApplication
@EnableEurekaServer
public class KobaPayDiscoveryServerApplication {
    public static void main(String[] args) {
        SpringApplication.run(KobaPayDiscoveryServerApplication.class, args);
    }
}

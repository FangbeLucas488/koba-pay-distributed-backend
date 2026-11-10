package ci.architectjuniors.kobapay.userwallet.configuration;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import ci.architectjuniors.kobapay.common.security.Role;
import ci.architectjuniors.kobapay.userwallet.configuration.properties.BootstrapAdminProperties;
import ci.architectjuniors.kobapay.userwallet.repository.UserRepository;
import ci.architectjuniors.kobapay.userwallet.service.user.UserProvisioner;
import ci.architectjuniors.kobapay.userwallet.utils.Identifiers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Creates the first administrator at startup (profile + wallet + Keycloak account with the ADMIN role), so the
 * admin routes are usable on a fresh environment. Runs only when {@code koba-pay.bootstrap-admin.email} is
 * set, and does nothing if that email already exists. A failure (Keycloak not ready...) is logged, never fatal.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@EnableConfigurationProperties(BootstrapAdminProperties.class)
public class AdminBootstrap implements ApplicationRunner {

    private final UserProvisioner provisioner;
    private final UserRepository userRepository;
    private final BootstrapAdminProperties admin;

    @Override
    public void run(ApplicationArguments args) {
        if (admin.email().isBlank()) {
            return;
        }
        if (admin.phone().isBlank() || admin.password().isBlank()) {
            log.warn("Bootstrap admin skipped: phone and password must be set along with the email");
            return;
        }
        if (userRepository.existsByEmail(Identifiers.normalizeEmail(admin.email()))) {
            log.info("Bootstrap admin already exists, nothing to do");
            return;
        }
        try {
            provisioner.provision(admin.lastName(), admin.firstName(), admin.phone(), admin.email(),
                    admin.password(), Role.ADMIN);
            log.info("Bootstrap admin created ({})", admin.email());
        } catch (RuntimeException e) {
            log.warn("Bootstrap admin could not be created: {}", e.getMessage());
        }
    }
}

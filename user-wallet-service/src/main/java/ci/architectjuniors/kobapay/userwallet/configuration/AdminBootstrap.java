package ci.architectjuniors.kobapay.userwallet.configuration;

import ci.architectjuniors.kobapay.common.security.Role;
import ci.architectjuniors.kobapay.userwallet.repository.UserRepository;
import ci.architectjuniors.kobapay.userwallet.service.user.UserProvisioner;
import ci.architectjuniors.kobapay.userwallet.utils.Identifiers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Creates the first administrator at startup (profile + wallet + Keycloak account with the ADMIN role), so the
 * admin routes are usable on a fresh environment. Runs only when {@code koba-pay.bootstrap-admin.email} is
 * set, and does nothing if that email already exists. A failure (Keycloak not ready...) is logged, never fatal.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

    private final UserProvisioner provisioner;
    private final UserRepository userRepository;

    @Value("${koba-pay.bootstrap-admin.email:}")
    private String email;

    @Value("${koba-pay.bootstrap-admin.phone:}")
    private String phone;

    @Value("${koba-pay.bootstrap-admin.password:}")
    private String password;

    @Value("${koba-pay.bootstrap-admin.first-name:Admin}")
    private String firstName;

    @Value("${koba-pay.bootstrap-admin.last-name:KobaPay}")
    private String lastName;

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank()) {
            return;
        }
        if (phone.isBlank() || password.isBlank()) {
            log.warn("Bootstrap admin skipped: phone and password must be set along with the email");
            return;
        }
        if (userRepository.existsByEmail(Identifiers.normalizeEmail(email))) {
            log.info("Bootstrap admin already exists, nothing to do");
            return;
        }
        try {
            provisioner.provision(lastName, firstName, phone, email, password, Role.ADMIN);
            log.info("Bootstrap admin created ({})", email);
        } catch (RuntimeException e) {
            log.warn("Bootstrap admin could not be created: {}", e.getMessage());
        }
    }
}
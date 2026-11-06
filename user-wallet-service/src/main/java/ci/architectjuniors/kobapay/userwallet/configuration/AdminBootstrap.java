package ci.architectjuniors.kobapay.userwallet.configuration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import ci.architectjuniors.kobapay.common.security.Role;
import ci.architectjuniors.kobapay.userwallet.repository.UserRepository;
import ci.architectjuniors.kobapay.userwallet.service.user.UserProvisioner;
import ci.architectjuniors.kobapay.userwallet.utils.Identifiers;

/**
 * Creates the first administrator at startup (profile + wallet + Keycloak account with the ADMIN role), so the
 * admin routes are usable on a fresh environment. Runs only when {@code koba-pay.bootstrap-admin.email} is
 * set, and does nothing if that email already exists. A failure (Keycloak not ready...) is logged, never fatal.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserProvisioner provisioner;
    private final UserRepository userRepository;
    private final String email;
    private final String phone;
    private final String password;
    private final String firstName;
    private final String lastName;

    public AdminBootstrap(UserProvisioner provisioner, UserRepository userRepository,
            @Value("${koba-pay.bootstrap-admin.email:}") String email,
            @Value("${koba-pay.bootstrap-admin.phone:}") String phone,
            @Value("${koba-pay.bootstrap-admin.password:}") String password,
            @Value("${koba-pay.bootstrap-admin.first-name:Admin}") String firstName,
            @Value("${koba-pay.bootstrap-admin.last-name:KobaPay}") String lastName) {
        this.provisioner = provisioner;
        this.userRepository = userRepository;
        this.email = email;
        this.phone = phone;
        this.password = password;
        this.firstName = firstName;
        this.lastName = lastName;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank()) {
            return;
        }
        if (phone.isBlank() || password.isBlank()) {
            LOG.warn("Bootstrap admin skipped: phone and password must be set along with the email");
            return;
        }
        if (userRepository.existsByEmail(Identifiers.normalizeEmail(email))) {
            LOG.info("Bootstrap admin already exists, nothing to do");
            return;
        }
        try {
            provisioner.provision(lastName, firstName, phone, email, password, Role.ADMIN);
            LOG.info("Bootstrap admin created ({})", email);
        } catch (RuntimeException e) {
            LOG.warn("Bootstrap admin could not be created: {}", e.getMessage());
        }
    }
}

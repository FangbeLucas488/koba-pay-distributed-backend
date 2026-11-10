package ci.architectjuniors.kobapay.userwallet.service.user;

import ci.architectjuniors.kobapay.common.exception.DuplicateResourceException;
import ci.architectjuniors.kobapay.common.security.Role;
import ci.architectjuniors.kobapay.userwallet.model.entity.UserEntity;
import ci.architectjuniors.kobapay.userwallet.model.entity.WalletEntity;
import ci.architectjuniors.kobapay.userwallet.repository.UserRepository;
import ci.architectjuniors.kobapay.userwallet.service.keycloak.KeycloakAdminClient;
import ci.architectjuniors.kobapay.userwallet.service.keycloak.NewKeycloakUser;
import ci.architectjuniors.kobapay.userwallet.utils.Identifiers;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.atomic.AtomicReference;

/**
 * Creates an account in both places: the KobaPay profile and its wallet (database), and the credentials
 * (Keycloak). The database insert comes first because the KobaPay id is sent to Keycloak, which puts it in
 * the tokens. If Keycloak fails the database transaction is rolled back; if the commit fails after Keycloak
 * accepted the account, the Keycloak account is deleted again.
 */
@Component
@RequiredArgsConstructor
public class UserProvisioner {

    private static final String PHONE_TAKEN = "Ce numéro de téléphone est déjà utilisé";
    private static final String EMAIL_TAKEN = "Cet email est déjà utilisé";

    private final UserRepository userRepository;
    private final KeycloakAdminClient keycloak;

    /** @throws DuplicateResourceException phone number or email already in use */
    @Transactional
    public UserEntity provision(String lastName, String firstName, String phoneNumber, String email,
                                String password, Role role) {
        String phone = Identifiers.normalizePhone(phoneNumber);
        String mail = Identifiers.normalizeEmail(email);
        if (userRepository.existsByPhoneNumber(phone)) {
            throw new DuplicateResourceException(PHONE_TAKEN);
        }
        if (userRepository.existsByEmail(mail)) {
            throw new DuplicateResourceException(EMAIL_TAKEN);
        }

        // Nothing to clean up if this fails: the account was not created.
        String keycloakId = keycloak.createUser(new NewKeycloakUser(phone, mail, password, role));
        try {
            UserEntity user = UserEntity.builder()
                    .lastName(lastName.trim())
                    .firstName(firstName.trim())
                    .phoneNumber(phone)
                    .email(mail)
                    .role(role)
                    .keycloakId(keycloakId)
                    .build();
            user.attachWallet(new WalletEntity());

            UserEntity saved = userRepository.saveAndFlush(user); // the only database write
            keycloak.updateUser(keycloakId, saved.getId(), phone, mail);
            return saved;
        } catch (DataIntegrityViolationException e) { // concurrent registration: a unique constraint caught it
            keycloak.deleteQuietly(keycloakId);
            throw new DuplicateResourceException("Téléphone ou email déjà utilisé");
        } catch (RuntimeException e) {
            keycloak.deleteQuietly(keycloakId);
            throw e;
        }
    }
}

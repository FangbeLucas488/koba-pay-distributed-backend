package ci.architectjuniors.kobapay.userwallet.service.user;

import ci.architectjuniors.kobapay.common.dto.PageResponse;
import ci.architectjuniors.kobapay.common.exception.BusinessRuleException;
import ci.architectjuniors.kobapay.common.exception.DuplicateResourceException;
import ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException;
import ci.architectjuniors.kobapay.common.security.Role;
import ci.architectjuniors.kobapay.userwallet.model.dto.user.UserRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.user.UserResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.user.UserUpdateRequest;
import ci.architectjuniors.kobapay.userwallet.model.entity.UserEntity;
import ci.architectjuniors.kobapay.userwallet.model.entity.WalletEntity;
import ci.architectjuniors.kobapay.userwallet.model.mapper.UserMapper;
import ci.architectjuniors.kobapay.userwallet.repository.UserRepository;
import ci.architectjuniors.kobapay.userwallet.service.keycloak.KeycloakAdminClient;
import ci.architectjuniors.kobapay.userwallet.utils.Identifiers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Locale;

/**
 * Implements user management and profile update rules.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private static final String RESOURCE = "Utilisateur";
    private static final String PHONE_TAKEN = "Ce numéro de téléphone est déjà utilisé";
    private static final String EMAIL_TAKEN = "Cet email est déjà utilisé";

    private final UserRepository userRepository;
    private final UserMapper mapper;
    private final UserProvisioner provisioner;
    private final KeycloakAdminClient keycloak;

    /**
     * Creates the profile, the wallet and the Keycloak account (credentials + role).
     */
    @Override
    public UserResponse create(UserRequest request) {
        return mapper.toResponse(provisioner.provision(request.lastName(), request.firstName(),
                request.phoneNumber(), request.email(), request.password(), request.role()));
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getById(Long id) {
        return mapper.toResponse(findOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserResponse> findAll(String search, Role role, Pageable pageable) {
        String s = search == null ? "" : search.trim();
        String term = s.isEmpty() ? "" : "%" + s.toLowerCase(Locale.ROOT) + "%";
        String phone = "%" + s.replaceAll("\\s+", "") + "%";
        return PageResponse.from(userRepository.search(role, term, phone, pageable).map(mapper::toResponse));
    }

    @Override
    @Transactional
    public UserResponse update(Long id, UserUpdateRequest request, Long actingUserId) {
        UserEntity user = findOrThrow(id);
        String phone = Identifiers.normalizePhone(request.phoneNumber());
        String email = Identifiers.normalizeEmail(request.email());
        if (userRepository.existsByPhoneNumberAndIdNot(phone, id)) throw new DuplicateResourceException(PHONE_TAKEN);
        if (userRepository.existsByEmailAndIdNot(email, id)) throw new DuplicateResourceException(EMAIL_TAKEN);
        if (id.equals(actingUserId) && request.role() != Role.ADMIN) {
            throw new BusinessRuleException("Vous ne pouvez pas retirer votre propre rôle administrateur");
        }

        user.setLastName(request.lastName().trim());
        user.setFirstName(request.firstName().trim());
        user.setPhoneNumber(phone);
        user.setEmail(email);
        Role previousRole = user.getRole();
        user.setRole(request.role());

        // Keycloak holds the login data and the role put in the tokens: keep it in sync.
        if (user.getKeycloakId() != null) {
            keycloak.updateUser(user.getKeycloakId(), user.getId(), phone, email);
            if (previousRole != request.role()) {
                keycloak.replaceRole(user.getKeycloakId(), request.role());
            }
        } else {
            log.warn("User {} has no Keycloak account: only the KobaPay profile was updated", id);
        }
        return mapper.toResponse(user);
    }

    @Override
    @Transactional
    public void delete(Long id, Long actingUserId) {
        if (id.equals(actingUserId)) {
            throw new BusinessRuleException("Vous ne pouvez pas supprimer votre propre compte");
        }
        UserEntity user = findOrThrow(id);
        WalletEntity wallet = user.getWallet();
        if (wallet != null) {
            if (wallet.getBalance().compareTo(BigDecimal.ZERO) > 0) {
                throw new BusinessRuleException(
                        "Suppression impossible : le portefeuille a encore un solde de %s XOF"
                                .formatted(wallet.getBalance()));
            }

        }
        userRepository.delete(user);
        if (user.getKeycloakId() != null) {
            keycloak.deleteUser(user.getKeycloakId());
        }
    }

    private UserEntity findOrThrow(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }

}

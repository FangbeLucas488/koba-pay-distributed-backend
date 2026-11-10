package ci.architectjuniors.kobapay.userwallet.service.auth;

import ci.architectjuniors.kobapay.common.exception.TooManyAttemptsException;
import ci.architectjuniors.kobapay.common.security.Role;
import ci.architectjuniors.kobapay.common.validation.Patterns;
import ci.architectjuniors.kobapay.userwallet.exception.InvalidCredentialsException;
import ci.architectjuniors.kobapay.userwallet.model.dto.auth.AuthResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.auth.LoginRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.auth.RefreshRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.auth.RegisterRequest;
import ci.architectjuniors.kobapay.userwallet.model.entity.UserEntity;
import ci.architectjuniors.kobapay.userwallet.model.mapper.UserMapper;
import ci.architectjuniors.kobapay.userwallet.repository.UserRepository;
import ci.architectjuniors.kobapay.userwallet.service.keycloak.KeycloakTokenClient;
import ci.architectjuniors.kobapay.userwallet.service.keycloak.KeycloakTokens;
import ci.architectjuniors.kobapay.userwallet.service.user.UserProvisioner;
import ci.architectjuniors.kobapay.userwallet.utils.Identifiers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.regex.Pattern;

/**
 * Authentication logic. Keycloak owns the credentials and the sessions: this class only translates the
 * KobaPay API (phone number or email + password, refresh token) into Keycloak calls and attaches the
 * KobaPay profile to the answer.
 *
 * <ul>
 *   <li>accessToken: JWT issued and signed by Keycloak (identity, role and scopes of the user);</li>
 *   <li>refreshToken: issued by Keycloak, single-use (rotation), used only to get a new accessToken.</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[a-zA-Z]{2,}$");

    private final UserProvisioner provisioner;
    private final KeycloakTokenClient keycloakTokens;
    private final UserRepository userRepository;
    private final LoginAttemptService attempts;
    private final UserMapper mapper;

    /**
     * Creates a USER account (profile, wallet at 0 XOF, Keycloak credentials) then logs it in.
     */
    @Override
    public AuthResponse register(RegisterRequest request) {
        UserEntity user = provisioner.provision(request.lastName(), request.firstName(), request.phoneNumber(),
                request.email(), request.password(), Role.USER); // the role is never provided by the client
        KeycloakTokens tokens = keycloakTokens.login(user.getPhoneNumber(), request.password());
        return toAuthResponse(tokens, user);
    }

    @Override
    public AuthResponse login(LoginRequest request) {
        String identifier = request.identifier().trim();
        boolean byEmail = identifier.contains("@");
        // Malformed identifiers are refused here: no Keycloak call, no lockout entry
        if (byEmail ? !EMAIL.matcher(identifier).matches() : !identifier.matches(Patterns.PHONE_CI)) {
            throw new InvalidCredentialsException();
        }
        // Keycloak usernames are the normalized phone numbers; emails are accepted as login too.
        String key = byEmail ? Identifiers.normalizeEmail(identifier) : Identifiers.normalizePhone(identifier);

        if (attempts.isLocked(key)) {
            throw new TooManyAttemptsException();
        }

        KeycloakTokens tokens;
        try {
            tokens = keycloakTokens.login(key, request.password());
        } catch (InvalidCredentialsException e) {
            attempts.recordFailure(key);
            throw e;
        }
        attempts.reset(key);

        UserEntity user = (byEmail ? userRepository.findByEmail(key) : userRepository.findByPhoneNumber(key))
                .orElse(null);
        if (user == null) {
            // Valid Keycloak account without KobaPay profile: do not leave a session open for it.
            log.warn("Keycloak account without KobaPay profile: {}", key);
            keycloakTokens.logout(tokens.refreshToken());
            throw new InvalidCredentialsException();
        }
        return toAuthResponse(tokens, user);
    }

    @Override
    public AuthResponse refresh(RefreshRequest request) {
        KeycloakTokens tokens = keycloakTokens.refresh(request.refreshToken());
        // No user profile: the client already has it from the login.
        return new AuthResponse(tokens.accessToken(), "Bearer", tokens.expiresIn(), null, tokens.refreshToken());
    }

    @Override
    public void logout(String refreshToken) {
        keycloakTokens.logout(refreshToken);
    }

    private AuthResponse toAuthResponse(KeycloakTokens tokens, UserEntity user) {
        return new AuthResponse(tokens.accessToken(), "Bearer", tokens.expiresIn(), mapper.toResponse(user),
                tokens.refreshToken());
    }
}

package ci.architectjuniors.kobapay.userwallet.service;
import ci.architectjuniors.kobapay.userwallet.configuration.Identifiers;
import ci.architectjuniors.kobapay.userwallet.configuration.JwtService;
import ci.architectjuniors.kobapay.userwallet.exception.DuplicateResourceException;
import ci.architectjuniors.kobapay.userwallet.exception.InvalidCredentialsException;
import ci.architectjuniors.kobapay.userwallet.exception.InvalidRefreshTokenException;
import ci.architectjuniors.kobapay.userwallet.exception.TooManyAttemptsException;
import ci.architectjuniors.kobapay.userwallet.model.dto.AuthResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.LoginRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.RefreshRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.RegisterRequest;
import ci.architectjuniors.kobapay.userwallet.model.entity.Role;
import ci.architectjuniors.kobapay.userwallet.model.entity.UserEntity;
import ci.architectjuniors.kobapay.userwallet.model.entity.WalletEntity;
import ci.architectjuniors.kobapay.userwallet.model.mapper.UserMapper;
import ci.architectjuniors.kobapay.userwallet.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Authentication logic: registration, login, session renewal and logout.
 *
 * How the tokens work (read this first if you are new to the project):
 * - accessToken: JWT valid for 1h, sent with every request. Short-lived, so
 * low risk if it leaks.
 * - refreshToken: random value valid for 30 days, used ONLY to obtain a new
 * accessToken without asking for the password again. It is single-use
 * (rotation).
 */
@Service
public class AuthServiceImpl implements AuthService {

    private static final String PHONE_TAKEN = "Ce numéro de téléphone est déjà utilisé";
    private static final String EMAIL_TAKEN = "Cet email est déjà utilisé";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final LoginAttemptService attempts;
    private final UserMapper mapper;
    /**
     * Dummy hash: same BCrypt cost when the user does not exist (timing attack
     * protection).
     */
    private final String dummyHash;

    public AuthServiceImpl(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
                           RefreshTokenService refreshTokenService, LoginAttemptService attempts, UserMapper mapper) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.attempts = attempts;
        this.mapper = mapper;
        this.dummyHash = passwordEncoder.encode("koba-pay-dummy-password");
    }

    /** Creates a user-role account and its initial zero-balance wallet. */
    @Override
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String phone = Identifiers.normalizePhone(request.phoneNumber());
        String email = Identifiers.normalizeEmail(request.email());
        if (userRepository.existsByPhoneNumber(phone)) {
            throw new DuplicateResourceException(PHONE_TAKEN);
        }
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException(EMAIL_TAKEN);
        }

        UserEntity user = UserEntity.builder()
                .lastName(request.lastName().trim())
                .firstName(request.firstName().trim())
                .phoneNumber(phone)
                .email(email)
                .passwordHash(passwordEncoder.encode(request.password()))
                .role(Role.USER) // never provided by the client
                .build();
        user.attachWallet(new WalletEntity());

        UserEntity saved;
        try {
            saved = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) { // concurrent registration: the unique constraint catches it
            throw new DuplicateResourceException("Téléphone ou email déjà utilisé");
        }
        return toAuthResponse(saved);
    }

    /**
     * No readOnly here: a refresh token is created in the database on every
     * successful login.
     */
    @Override
    @Transactional
    public AuthResponse login(LoginRequest request) {
        String identifier = request.identifier().trim();
        boolean byEmail = identifier.contains("@");
        String key = byEmail ? Identifiers.normalizeEmail(identifier) : Identifiers.normalizePhone(identifier);

        if (attempts.isLocked(key)) {
            throw new TooManyAttemptsException();
        }

        Optional<UserEntity> found = byEmail ? userRepository.findByEmail(key)
                : userRepository.findByPhoneNumber(key);
        boolean valid = passwordEncoder.matches(request.password(),
                found.map(UserEntity::getPasswordHash).orElse(dummyHash));

        if (found.isEmpty() || !valid) {
            attempts.recordFailure(key); // also counted for non-existent accounts: no account enumeration
            throw new InvalidCredentialsException();
        }
        attempts.reset(key);
        return toAuthResponse(found.get());
    }

    /**
     * Renews the session: valid refresh token -> new accessToken + new
     * refresh token.
     *
     * WARNING: there is intentionally no @Transactional on this method. If an
     * already
     * used token is presented (possible theft), RefreshTokenService revokes the
     * whole
     * session and then throws an exception. An enclosing transaction here would
     * cancel that revocation (rollback).
     */
    @Override
    public AuthResponse refresh(RefreshRequest request) {
        // 1. Checks the old token, consumes it and creates a new one (throws an
        // exception otherwise).
        var rotation = refreshTokenService.rotate(request.refreshToken());

        // 2. We reload the user from the database: their role may have changed, or the
        // account may have been deleted.
        UserEntity user = userRepository.findById(rotation.userId())
                .orElseThrow(InvalidRefreshTokenException::new);

        // 3. New accessToken. No user profile: the client already has it from
        // the login.
        return new AuthResponse(jwtService.generate(user.getId(), user.getRole()), "Bearer",
                jwtService.expiresInSeconds(), null, rotation.newRawToken());
    }

    /** Logout: the session (all its refresh tokens) becomes unusable. */
    @Override
    public void logout(String refreshToken) {
        refreshTokenService.revoke(refreshToken);
    }

    /**
     * Response shared by register and login: accessToken + profile + refresh token
     * of a NEW session.
     */
    private AuthResponse toAuthResponse(UserEntity user) {
        String refreshToken = refreshTokenService.issue(user.getId());
        return new AuthResponse(jwtService.generate(user.getId(), user.getRole()), "Bearer",
                jwtService.expiresInSeconds(), mapper.toResponse(user), refreshToken);
    }
}
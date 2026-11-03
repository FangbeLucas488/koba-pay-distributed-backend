package ci.architectjuniors.kobapay.userwallet.service.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

import ci.architectjuniors.kobapay.userwallet.configuration.properties.RefreshTokenProperties;
import ci.architectjuniors.kobapay.userwallet.exception.InvalidRefreshTokenException;
import ci.architectjuniors.kobapay.userwallet.model.entity.RefreshToken;
import ci.architectjuniors.kobapay.userwallet.repository.RefreshTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

/**
 * Manages the lifecycle of refresh tokens:
 * issuance (login) -> rotation (refresh) -> revocation (logout).
 */
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    /**
     * Cryptographically secure random generator (never java.util.Random for a
     * secret!).
     */
    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository repository;
    private final RefreshTokenProperties props;

    /**
     * Result of a rotation: who owns the token + the new raw token to send
     * back.
     */
    public record Rotation(Long userId, String newRawToken) {
    }

    /**
     * Called on login/register: starts a NEW session (new family).
     */
    @Transactional
    public String issue(Long userId) {
        return create(userId, UUID.randomUUID().toString());
    }

    /**
     * Exchanges a valid refresh token for a new one (rotation).
     *
     * noRollbackFor is CRUCIAL: when a reuse is detected we revoke the
     * family
     * THEN throw an exception. Without this option, Spring would cancel the
     * revocation
     * (rollback) and the attacker would keep access.
     */
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public Rotation rotate(String rawToken) {
        RefreshToken current = repository.findByTokenHash(hash(rawToken))
                .orElseThrow(InvalidRefreshTokenException::new);

        // Token already consumed: either a client bug or a theft. To be safe we cut
        // the entire session.
        if (current.isRevoked()) {
            repository.revokeFamily(current.getFamilyId());
            throw new InvalidRefreshTokenException();
        }
        if (current.getExpiresAt().isBefore(Instant.now())) {
            throw new InvalidRefreshTokenException();
        }

        // Single use: the old token will never work again.
        current.setRevoked(true);
        String next = create(current.getUserId(), current.getFamilyId());
        return new Rotation(current.getUserId(), next);
    }

    /**
     * Logout: revokes the whole session. Silent if the token is unknown
     * (idempotent).
     */
    @Transactional
    public void revoke(String rawToken) {
        repository.findByTokenHash(hash(rawToken))
                .ifPresent(t -> repository.revokeFamily(t.getFamilyId()));
    }

    private String create(Long userId, String familyId) {
        // 32 random bytes = 256 bits, impossible to guess. Encoded in Base64URL
        // to travel safely in JSON/HTTP.
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        RefreshToken entity = new RefreshToken();
        entity.setTokenHash(hash(raw)); // we store the hash, not the raw value
        entity.setUserId(userId);
        entity.setFamilyId(familyId);
        entity.setCreatedAt(Instant.now());
        entity.setExpiresAt(Instant.now().plus(props.expiration()));
        entity.setRevoked(false);
        repository.save(entity);
        return raw; // the only time the raw value exists: we send it back to the client
    }

    /** SHA-256 in hexadecimal. Package-visible for tests. */
    public static String hash(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponible", e); // cannot happen on a standard JVM
        }
    }
}
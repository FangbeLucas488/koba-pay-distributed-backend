package ci.architectjuniors.kobapay.userwallet.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import ci.architectjuniors.kobapay.userwallet.configuration.properties.RefreshTokenProperties;
import ci.architectjuniors.kobapay.userwallet.exception.InvalidRefreshTokenException;
import ci.architectjuniors.kobapay.userwallet.model.entity.RefreshToken;
import ci.architectjuniors.kobapay.userwallet.repository.RefreshTokenRepository;
import ci.architectjuniors.kobapay.userwallet.service.auth.RefreshTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;


/**
 * Service-logic tests for {@link RefreshTokenService}.
 *
 * <p>Only the {@link RefreshTokenRepository} is mocked. The tests prove the security rules:
 * the raw token is never stored (only its hash), a token works once (rotation), and re-using a
 * consumed token revokes the whole session.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("RefreshTokenService")
class RefreshTokenServiceTest {

    private static final Duration LIFETIME = Duration.ofDays(30);
    private static final String RAW_TOKEN = "raw-token-sent-by-the-client";
    private static final String FAMILY_ID = "family-1";
    private static final Long USER_ID = 1L;

    @Mock
    private RefreshTokenRepository repository;

    private RefreshTokenService service;

    @BeforeEach
    void setUp() {
        service = new RefreshTokenService(repository, new RefreshTokenProperties(LIFETIME));
    }

    /** A token as the database would return it for RAW_TOKEN. */
    private static RefreshToken storedToken(boolean revoked, Instant expiresAt) {
        RefreshToken token = new RefreshToken();
        token.setTokenHash(RefreshTokenService.hash(RAW_TOKEN));
        token.setUserId(USER_ID);
        token.setFamilyId(FAMILY_ID);
        token.setCreatedAt(Instant.now().minusSeconds(60));
        token.setExpiresAt(expiresAt);
        token.setRevoked(revoked);
        return token;
    }

    private RefreshToken lastSavedToken() {
        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository).save(captor.capture());
        return captor.getValue();
    }

    // ------------------------------------------------------------------
    // issue (login / register)
    // ------------------------------------------------------------------

    @Test
    @DisplayName("issue: stores only the SHA-256 hash of the token returned to the client")
    void issue_storesHashNotRawToken() {
        String raw = service.issue(USER_ID);

        RefreshToken saved = lastSavedToken();
        assertThat(saved.getTokenHash()).isEqualTo(RefreshTokenService.hash(raw)).isNotEqualTo(raw);
        assertThat(saved.getTokenHash()).hasSize(64); // SHA-256 in hexadecimal
        assertThat(raw).hasSize(43); // 32 random bytes in unpadded Base64URL
    }

    @Test
    @DisplayName("issue: the token belongs to the user, is valid for 30 days and starts a new session")
    void issue_createsActiveTokenForUserWithConfiguredLifetime() {
        Instant before = Instant.now();

        service.issue(USER_ID);

        RefreshToken saved = lastSavedToken();
        assertThat(saved.getUserId()).isEqualTo(USER_ID);
        assertThat(saved.isRevoked()).isFalse();
        assertThat(saved.getFamilyId()).isNotBlank();
        assertThat(saved.getExpiresAt()).isAfterOrEqualTo(before.plus(LIFETIME));
        assertThat(saved.getExpiresAt()).isBeforeOrEqualTo(Instant.now().plus(LIFETIME));
    }

    @Test
    @DisplayName("issue: two logins never produce the same token nor the same session")
    void issue_twoCalls_produceDifferentTokensAndFamilies() {
        String first = service.issue(USER_ID);
        String second = service.issue(USER_ID);

        assertThat(first).isNotEqualTo(second);
        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository, org.mockito.Mockito.times(2)).save(captor.capture());
        assertThat(captor.getAllValues().get(0).getFamilyId())
                .isNotEqualTo(captor.getAllValues().get(1).getFamilyId());
    }

    // ------------------------------------------------------------------
    // rotate (refresh)
    // ------------------------------------------------------------------

    @Test
    @DisplayName("rotate: consumes the old token and issues a new one in the SAME session")
    void rotate_validToken_revokesOldAndIssuesNewInSameFamily() {
        RefreshToken current = storedToken(false, Instant.now().plus(Duration.ofDays(1)));
        when(repository.findByTokenHash(RefreshTokenService.hash(RAW_TOKEN))).thenReturn(Optional.of(current));

        RefreshTokenService.Rotation rotation = service.rotate(RAW_TOKEN);

        assertThat(current.isRevoked()).isTrue();
        assertThat(rotation.userId()).isEqualTo(USER_ID);
        assertThat(rotation.newRawToken()).isNotEqualTo(RAW_TOKEN);

        RefreshToken next = lastSavedToken();
        assertThat(next.getFamilyId()).isEqualTo(FAMILY_ID);
        assertThat(next.getUserId()).isEqualTo(USER_ID);
        assertThat(next.isRevoked()).isFalse();
        assertThat(next.getTokenHash()).isEqualTo(RefreshTokenService.hash(rotation.newRawToken()));
    }

    @Test
    @DisplayName("rotate: unknown token is rejected")
    void rotate_unknownToken_throwsInvalidRefreshToken() {
        when(repository.findByTokenHash(RefreshTokenService.hash(RAW_TOKEN))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.rotate(RAW_TOKEN)).isInstanceOf(InvalidRefreshTokenException.class);

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("rotate: expired token is rejected and no new token is issued")
    void rotate_expiredToken_throwsInvalidRefreshToken() {
        RefreshToken expired = storedToken(false, Instant.now().minusSeconds(1));
        when(repository.findByTokenHash(RefreshTokenService.hash(RAW_TOKEN))).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> service.rotate(RAW_TOKEN)).isInstanceOf(InvalidRefreshTokenException.class);

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("rotate: re-using an already consumed token revokes the WHOLE session (possible theft)")
    void rotate_alreadyUsedToken_revokesFamilyAndThrows() {
        RefreshToken consumed = storedToken(true, Instant.now().plus(Duration.ofDays(1)));
        when(repository.findByTokenHash(RefreshTokenService.hash(RAW_TOKEN))).thenReturn(Optional.of(consumed));

        assertThatThrownBy(() -> service.rotate(RAW_TOKEN)).isInstanceOf(InvalidRefreshTokenException.class);

        verify(repository).revokeFamily(FAMILY_ID);
        verify(repository, never()).save(any());
    }

    // ------------------------------------------------------------------
    // revoke (logout)
    // ------------------------------------------------------------------

    @Test
    @DisplayName("revoke: logout revokes the whole session of the token")
    void revoke_knownToken_revokesItsFamily() {
        RefreshToken current = storedToken(false, Instant.now().plus(Duration.ofDays(1)));
        when(repository.findByTokenHash(RefreshTokenService.hash(RAW_TOKEN))).thenReturn(Optional.of(current));

        service.revoke(RAW_TOKEN);

        verify(repository).revokeFamily(FAMILY_ID);
    }

    @Test
    @DisplayName("revoke: unknown token is silently ignored (logout is idempotent)")
    void revoke_unknownToken_doesNothing() {
        when(repository.findByTokenHash(RefreshTokenService.hash(RAW_TOKEN))).thenReturn(Optional.empty());

        service.revoke(RAW_TOKEN);

        verify(repository, never()).revokeFamily(any());
    }
}

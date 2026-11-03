package ci.architectjuniors.kobapay.userwallet.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.util.Optional;

import ci.architectjuniors.kobapay.userwallet.model.dto.auth.AuthResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.auth.LoginRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.auth.RefreshRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.auth.RegisterRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.user.UserResponse;
import ci.architectjuniors.kobapay.userwallet.service.auth.JwtService;
import ci.architectjuniors.kobapay.common.exception.DuplicateResourceException;
import ci.architectjuniors.kobapay.userwallet.exception.InvalidCredentialsException;
import ci.architectjuniors.kobapay.userwallet.exception.InvalidRefreshTokenException;
import ci.architectjuniors.kobapay.common.exception.TooManyAttemptsException;
import ci.architectjuniors.kobapay.common.security.Role;
import ci.architectjuniors.kobapay.userwallet.model.entity.UserEntity;
import ci.architectjuniors.kobapay.userwallet.model.mapper.UserMapper;
import ci.architectjuniors.kobapay.userwallet.repository.UserRepository;
import ci.architectjuniors.kobapay.userwallet.service.auth.AuthServiceImpl;
import ci.architectjuniors.kobapay.userwallet.service.auth.LoginAttemptService;
import ci.architectjuniors.kobapay.userwallet.service.auth.RefreshTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;


/**
 * Unit tests for AuthServiceImpl: all dependencies are mocked,
 * and no database or server is started. Only the service's own logic is
 * verified.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final String PHONE = "+2250701020304";
    private static final String EMAIL = "yoann@kobapay.ci";

    @Mock
    UserRepository userRepository;
    @Mock
    PasswordEncoder passwordEncoder;
    @Mock
    JwtService jwtService;
    @Mock // NEW: manages refresh tokens (tested separately in
    // RefreshTokenServiceTest)
    RefreshTokenService refreshTokenService;
    @Mock
    LoginAttemptService attempts;
    @Mock
    UserMapper mapper;

    AuthServiceImpl service;

    @BeforeEach
    void setUp() {
        // MODIFIED: refreshTokenService is the 4th constructor parameter
        service = new AuthServiceImpl(userRepository, passwordEncoder, jwtService, refreshTokenService, attempts,
                mapper);
    }

    private static RegisterRequest registerRequest() {
        return new RegisterRequest("  Emmanuel ", " Yoann", "0701020304", "  Yoann@KobaPay.ci ", "Secret123");
    }

    private static UserEntity storedUser() {
        return UserEntity.builder().id(1L).lastName("Emmanuel").firstName("Yoann")
                .phoneNumber(PHONE).email(EMAIL).passwordHash("hash").role(Role.USER).build();
    }

    // ---------- register ----------

    @Test
    void register_success_hashesPasswordNormalizesDataAndCreatesWallet() {
        when(passwordEncoder.encode("Secret123")).thenReturn("hash");
        when(userRepository.saveAndFlush(any(UserEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(jwtService.generate(any(), eq(Role.USER))).thenReturn("jwt");
        when(jwtService.expiresInSeconds()).thenReturn(3600L); // MODIFIED: 1h
        when(refreshTokenService.issue(any())).thenReturn("refresh"); // NEW
        UserResponse userResponse = mock(UserResponse.class);
        when(mapper.toResponse(any(UserEntity.class))).thenReturn(userResponse);

        AuthResponse response = service.register(registerRequest());

        ArgumentCaptor<UserEntity> captor = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository).saveAndFlush(captor.capture());
        UserEntity saved = captor.getValue();
        assertThat(saved.getPasswordHash()).isEqualTo("hash").isNotEqualTo("Secret123");
        assertThat(saved.getRole()).isEqualTo(Role.USER);
        assertThat(saved.getPhoneNumber()).isEqualTo(PHONE);
        assertThat(saved.getEmail()).isEqualTo(EMAIL);
        assertThat(saved.getLastName()).isEqualTo("Emmanuel");
        assertThat(saved.getWallet()).isNotNull();
        assertThat(saved.getWallet().getUser()).isSameAs(saved);
        assertThat(response.accessToken()).isEqualTo("jwt");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(3600L);
        assertThat(response.user()).isSameAs(userResponse);
        assertThat(response.refreshToken()).isEqualTo("refresh"); // NEW
    }

    @Test
    void register_phoneAlreadyUsed_throwsDuplicate() {
        when(userRepository.existsByPhoneNumber(PHONE)).thenReturn(true);

        assertThatThrownBy(() -> service.register(registerRequest()))
                .isInstanceOf(DuplicateResourceException.class);

        verify(userRepository, never()).saveAndFlush(any());
        verifyNoInteractions(refreshTokenService); // NEW: no session is created on failure
    }

    @Test
    void register_emailAlreadyUsed_throwsDuplicate() {
        when(userRepository.existsByEmail(EMAIL)).thenReturn(true);

        assertThatThrownBy(() -> service.register(registerRequest()))
                .isInstanceOf(DuplicateResourceException.class);

        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void register_concurrentInsert_isTranslatedToDuplicate() {
        when(userRepository.saveAndFlush(any(UserEntity.class)))
                .thenThrow(new DataIntegrityViolationException("uk_users_email"));

        assertThatThrownBy(() -> service.register(registerRequest()))
                .isInstanceOf(DuplicateResourceException.class);
    }

    // ---------- login ----------

    @Test
    void login_byPhone_success_resetsAttemptsAndIssuesRefreshToken() {
        when(userRepository.findByPhoneNumber(PHONE)).thenReturn(Optional.of(storedUser()));
        when(passwordEncoder.matches("Secret123", "hash")).thenReturn(true);
        when(jwtService.generate(1L, Role.USER)).thenReturn("jwt");
        when(refreshTokenService.issue(1L)).thenReturn("refresh"); // NEW

        AuthResponse response = service.login(new LoginRequest("0701020304", "Secret123"));

        assertThat(response.accessToken()).isEqualTo("jwt");
        assertThat(response.refreshToken()).isEqualTo("refresh"); // NEW
        verify(attempts).reset(PHONE);
        verify(attempts, never()).recordFailure(any());
    }

    @Test
    void login_byEmail_isCaseInsensitive() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(storedUser()));
        when(passwordEncoder.matches("Secret123", "hash")).thenReturn(true);
        when(jwtService.generate(1L, Role.USER)).thenReturn("jwt");

        AuthResponse response = service.login(new LoginRequest(" Yoann@KobaPay.ci ", "Secret123"));

        assertThat(response.accessToken()).isEqualTo("jwt");
        verify(attempts).reset(EMAIL);
    }

    @Test
    void login_wrongPassword_recordsFailureAndThrows() {
        when(userRepository.findByPhoneNumber(PHONE)).thenReturn(Optional.of(storedUser()));
        when(passwordEncoder.matches("Mauvais123", "hash")).thenReturn(false);

        assertThatThrownBy(() -> service.login(new LoginRequest("0701020304", "Mauvais123")))
                .isInstanceOf(InvalidCredentialsException.class);

        verify(attempts).recordFailure(PHONE);
        verify(attempts, never()).reset(any());
        verify(jwtService, never()).generate(any(), any());
        verifyNoInteractions(refreshTokenService); // NEW: wrong password = no refresh token issued
    }

    @Test
    void login_unknownUser_stillChecksPasswordAndThrowsSameError() {
        when(userRepository.findByPhoneNumber(PHONE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(new LoginRequest("0701020304", "Secret123")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Identifiants invalides");

        verify(passwordEncoder).matches(eq("Secret123"), any()); // equivalent response time (prevents user enumeration via timing)
        verify(attempts).recordFailure(PHONE);
    }

    @Test
    void login_lockedAccount_throwsTooManyAttemptsWithoutHittingDatabase() {
        when(attempts.isLocked(PHONE)).thenReturn(true);

        assertThatThrownBy(() -> service.login(new LoginRequest("0701020304", "Secret123")))
                .isInstanceOf(TooManyAttemptsException.class);

        verifyNoInteractions(userRepository);
        verifyNoInteractions(refreshTokenService); // NEW
    }

    // ---------- refresh (NEW) ----------

    @Test
    void refresh_valid_returnsNewAccessAndRefreshTokens() {
        // The rotation (verify + consume the old token + create the new one) is mocked:
        // its real behavior is tested in RefreshTokenServiceTest.
        when(refreshTokenService.rotate("old"))
                .thenReturn(new RefreshTokenService.Rotation(1L, "newRefresh"));
        when(userRepository.findById(1L)).thenReturn(Optional.of(storedUser()));
        when(jwtService.generate(1L, Role.USER)).thenReturn("newJwt");
        when(jwtService.expiresInSeconds()).thenReturn(3600L);

        AuthResponse response = service.refresh(new RefreshRequest("old"));

        assertThat(response.accessToken()).isEqualTo("newJwt");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(3600L);
        assertThat(response.refreshToken()).isEqualTo("newRefresh");
        assertThat(response.user()).isNull(); // the client already has the profile from the login response
    }

    @Test
    void refresh_invalidToken_propagatesExceptionWithoutTouchingUsers() {
        when(refreshTokenService.rotate("bad")).thenThrow(new InvalidRefreshTokenException());

        assertThatThrownBy(() -> service.refresh(new RefreshRequest("bad")))
                .isInstanceOf(InvalidRefreshTokenException.class);

        verifyNoInteractions(userRepository);
        verify(jwtService, never()).generate(any(), any());
    }

    @Test
    void refresh_userDeletedMeanwhile_throwsInvalidRefreshToken() {
        // The token is valid but the account no longer exists: no access token must
        // be issued.
        when(refreshTokenService.rotate("old"))
                .thenReturn(new RefreshTokenService.Rotation(1L, "newRefresh"));
        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.refresh(new RefreshRequest("old")))
                .isInstanceOf(InvalidRefreshTokenException.class);

        verify(jwtService, never()).generate(any(), any());
    }

    // ---------- logout (NEW) ----------

    @Test
    void logout_revokesTheSession() {
        service.logout("tok");

        verify(refreshTokenService).revoke("tok");
    }
}
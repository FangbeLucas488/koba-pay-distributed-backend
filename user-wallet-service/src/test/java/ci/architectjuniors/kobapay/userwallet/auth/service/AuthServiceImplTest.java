package ci.architectjuniors.kobapay.userwallet.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import ci.architectjuniors.kobapay.common.exception.TooManyAttemptsException;
import ci.architectjuniors.kobapay.common.security.Role;
import ci.architectjuniors.kobapay.userwallet.exception.InvalidCredentialsException;
import ci.architectjuniors.kobapay.userwallet.model.dto.auth.AuthResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.auth.LoginRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.auth.RefreshRequest;
import ci.architectjuniors.kobapay.userwallet.model.entity.UserEntity;
import ci.architectjuniors.kobapay.userwallet.model.mapper.UserMapper;
import ci.architectjuniors.kobapay.userwallet.repository.UserRepository;
import ci.architectjuniors.kobapay.userwallet.service.auth.AuthServiceImpl;
import ci.architectjuniors.kobapay.userwallet.service.auth.LoginAttemptService;
import ci.architectjuniors.kobapay.userwallet.service.keycloak.KeycloakTokenClient;
import ci.architectjuniors.kobapay.userwallet.service.keycloak.KeycloakTokens;
import ci.architectjuniors.kobapay.userwallet.service.user.UserProvisioner;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final KeycloakTokens TOKENS = new KeycloakTokens("access", "refresh", 900);

    @Mock
    private UserProvisioner provisioner;
    @Mock
    private KeycloakTokenClient keycloakTokens;
    @Mock
    private UserRepository userRepository;
    @Mock
    private LoginAttemptService attempts;

    private AuthServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AuthServiceImpl(provisioner, keycloakTokens, userRepository, attempts,
                Mappers.getMapper(UserMapper.class));
    }

    private UserEntity user() {
        return UserEntity.builder().id(5L).lastName("Kouassi").firstName("Yoann").phoneNumber("+2250712345678")
                .email("yoann@mail.ci").role(Role.USER).build();
    }

    @Test
    void login_byPhone_returnsKeycloakTokensAndProfile() {
        when(keycloakTokens.login("+2250712345678", "Secret123")).thenReturn(TOKENS);
        when(userRepository.findByPhoneNumber("+2250712345678")).thenReturn(Optional.of(user()));

        AuthResponse response = service.login(new LoginRequest("0712345678", "Secret123"));

        assertThat(response.accessToken()).isEqualTo("access");
        assertThat(response.refreshToken()).isEqualTo("refresh");
        assertThat(response.user().email()).isEqualTo("yoann@mail.ci");
        verify(attempts).reset("+2250712345678");
    }

    @Test
    void login_withWrongPassword_recordsTheFailure() {
        when(keycloakTokens.login("yoann@mail.ci", "bad")).thenThrow(new InvalidCredentialsException());

        assertThatThrownBy(() -> service.login(new LoginRequest("Yoann@Mail.ci", "bad")))
                .isInstanceOf(InvalidCredentialsException.class);

        verify(attempts).recordFailure("yoann@mail.ci");
    }

    @Test
    void login_whenLocked_neverCallsKeycloak() {
        when(attempts.isLocked("+2250712345678")).thenReturn(true);

        assertThatThrownBy(() -> service.login(new LoginRequest("0712345678", "Secret123")))
                .isInstanceOf(TooManyAttemptsException.class);

        verify(keycloakTokens, never()).login(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void login_withMalformedEmail_isRefusedWithoutCallingKeycloak() {
        assertThatThrownBy(() -> service.login(new LoginRequest("e@@mmanuelyoann@gmail.com", "Secret123")))
                .isInstanceOf(InvalidCredentialsException.class);

        verifyNoInteractions(keycloakTokens, attempts);
    }

    @Test
    void refresh_returnsTheRotatedTokensWithoutProfile() {
        when(keycloakTokens.refresh("old")).thenReturn(TOKENS);

        AuthResponse response = service.refresh(new RefreshRequest("old"));

        assertThat(response.refreshToken()).isEqualTo("refresh");
        assertThat(response.user()).isNull();
    }
}

package ci.architectjuniors.kobapay.userwallet.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;

import ci.architectjuniors.kobapay.common.exception.DuplicateResourceException;
import ci.architectjuniors.kobapay.common.security.Role;
import ci.architectjuniors.kobapay.userwallet.exception.KeycloakException;
import ci.architectjuniors.kobapay.userwallet.model.entity.UserEntity;
import ci.architectjuniors.kobapay.userwallet.repository.UserRepository;
import ci.architectjuniors.kobapay.userwallet.service.keycloak.KeycloakAdminClient;
import ci.architectjuniors.kobapay.userwallet.service.keycloak.NewKeycloakUser;
import ci.architectjuniors.kobapay.userwallet.service.user.UserProvisioner;

@ExtendWith(MockitoExtension.class)
class UserProvisionerTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private KeycloakAdminClient keycloak;
    @Mock
    private PlatformTransactionManager transactionManager;

    private UserProvisioner provisioner;

    @BeforeEach
    void setUp() {
        provisioner = new UserProvisioner(userRepository, keycloak, transactionManager);
    }

    @Test
    void provision_createsProfileWalletAndKeycloakAccount() {
        when(userRepository.saveAndFlush(any(UserEntity.class))).thenAnswer(call -> {
            UserEntity saved = call.getArgument(0);
            saved.setId(7L);
            return saved;
        });
        when(keycloak.createUser(any(NewKeycloakUser.class))).thenReturn("kc-7");

        UserEntity user = provisioner.provision(" Kouassi ", "Yoann", "0712345678", "Yoann@Mail.CI", "Secret123",
                Role.USER);

        assertThat(user.getKeycloakId()).isEqualTo("kc-7");
        assertThat(user.getPhoneNumber()).isEqualTo("+2250712345678");
        assertThat(user.getEmail()).isEqualTo("yoann@mail.ci");
        assertThat(user.getWallet()).isNotNull();
        ArgumentCaptor<NewKeycloakUser> sent = ArgumentCaptor.forClass(NewKeycloakUser.class);
        verify(keycloak).createUser(sent.capture());
        assertThat(sent.getValue().userId()).isEqualTo(7L);
        assertThat(sent.getValue().role()).isEqualTo(Role.USER);
    }

    @Test
    void provision_withUsedPhone_savesNothing() {
        when(userRepository.existsByPhoneNumber("+2250712345678")).thenReturn(true);

        assertThatThrownBy(() -> provisioner.provision("Kouassi", "Yoann", "0712345678", "y@mail.ci", "Secret123",
                Role.USER)).isInstanceOf(DuplicateResourceException.class);

        verify(userRepository, never()).saveAndFlush(any());
        verify(keycloak, never()).createUser(any());
    }

    @Test
    void provision_whenKeycloakFails_propagatesTheError() {
        when(userRepository.saveAndFlush(any(UserEntity.class))).thenAnswer(call -> call.getArgument(0));
        when(keycloak.createUser(any(NewKeycloakUser.class))).thenThrow(new KeycloakException("down", null));

        assertThatThrownBy(() -> provisioner.provision("Kouassi", "Yoann", "0712345678", "y@mail.ci", "Secret123",
                Role.USER)).isInstanceOf(KeycloakException.class);

        verify(keycloak, never()).deleteQuietly(any());
    }
}

package ci.architectjuniors.kobapay.userwallet.user.service;

import ci.architectjuniors.kobapay.common.exception.BusinessRuleException;
import ci.architectjuniors.kobapay.common.exception.DuplicateResourceException;
import ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException;
import ci.architectjuniors.kobapay.common.dto.PageResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.user.UserRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.user.UserResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.user.UserUpdateRequest;
import ci.architectjuniors.kobapay.common.security.Role;
import ci.architectjuniors.kobapay.userwallet.model.entity.UserEntity;
import ci.architectjuniors.kobapay.userwallet.model.entity.WalletEntity;
import ci.architectjuniors.kobapay.userwallet.model.mapper.UserMapper;
import ci.architectjuniors.kobapay.userwallet.repository.UserRepository;
import ci.architectjuniors.kobapay.userwallet.service.user.UserServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import ci.architectjuniors.kobapay.userwallet.service.keycloak.KeycloakAdminClient;
import ci.architectjuniors.kobapay.userwallet.service.user.UserProvisioner;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;


/**
 * Unit tests for {@link UserServiceImpl}.
 *
 * <h3>What is a unit test?</h3>
 * A unit test checks ONE class in isolation: no Spring, no database, no
 * network. Here we only test the logic of the service; the classes it depends
 * on (repositories, password encoder) are replaced by <b>mocks</b>: fake
 * objects that we control ourselves.
 *
 * <h3>How to read these tests</h3>
 * Each test follows the "Given / When / Then" pattern:
 * <ul>
 * <li><b>Given</b>: we prepare the scene (data, behaviour of the mocks);</li>
 * <li><b>When</b>: we call the method under test;</li>
 * <li><b>Then</b>: we check the result and the side effects.</li>
 * </ul>
 *
 * <h3>Tools used</h3>
 * <ul>
 * <li><b>JUnit 5</b>: runs the methods annotated with {@code @Test};</li>
 * <li><b>Mockito</b>: creates mocks ({@code @Mock}), programs their answers
 * ({@code when(...).thenReturn(...)}) and checks calls
 * ({@code verify(...)});</li>
 * <li><b>AssertJ</b>: readable assertions
 * ({@code assertThat(x).isEqualTo(y)}).</li>
 * </ul>
 *
 * <h3>Request bodies</h3>
 * The request records are only built in the {@code buildXxxRequest} helpers
 * below, so if a DTO changes, only those helpers need to be updated.
 *
 * Run only this class:
 * {@code ./mvnw test -Dtest=UserServiceImplTest}
 */
// Enables Mockito for this class: it creates the @Mock objects before each
// test and reports unused stubs (a when(...) never triggered = badly written
// test).
@ExtendWith(MockitoExtension.class)
@DisplayName("UserServiceImpl")
class UserServiceImplTest {

    private static final Long EXISTING_USER_ID = 1L;
    private static final Long UNKNOWN_USER_ID = 99L;
    private static final Long CURRENT_ADMIN_ID = 5L;
    private static final Long WALLET_ID = 10L;

    private static final String RAW_PASSWORD = "Secret123";
    private static final String ENCODED_PASSWORD = "encoded-secret-hash";

    // Fake repository of users: no real database is touched.
    @Mock
    private UserRepository userRepository;


    // Fakes of the two collaborators that talk to Keycloak / create accounts.
    @Mock
    private UserProvisioner provisioner;

    @Mock
    private KeycloakAdminClient keycloak;

    // The class under test, built by hand in setUp() with the mocks.
    private UserServiceImpl userService;

    // Runs BEFORE EACH test: every test starts with a brand new service,
    // so tests are independent from each other.
    @BeforeEach
    void setUp() {
        // UserMapper is a simple converter without dependencies: we use the real one
        // rather than a mock, which also tests the conversion along the way.
        userService = new UserServiceImpl(userRepository,
                Mappers.getMapper(UserMapper.class), provisioner, keycloak);
    }

    // ------------------------------------------------------------------
    // Helper: "create user" request.
    // ------------------------------------------------------------------
    private UserRequest buildCreateRequest(String lastName, String firstName, String phoneNumber,
                                           String email, Role role) {
        return new UserRequest(lastName, firstName, phoneNumber, email, RAW_PASSWORD, role);
    }

    // Note the capital letters in the email: the service must lowercase it.
    private UserRequest buildDefaultCreateRequest() {
        return buildCreateRequest("Kouassi", "Yoann", "+2250712345678", "Yoann@Mail.CI", Role.USER);
    }

    // ------------------------------------------------------------------
    // Helper: "update user" request (no password: it cannot be changed here)
    // ------------------------------------------------------------------
    private UserUpdateRequest buildUpdateRequest(String lastName, String firstName, String phoneNumber,
                                                 String email, Role role) {
        return new UserUpdateRequest(lastName, firstName, phoneNumber, email, role);
    }

    private UserUpdateRequest buildDefaultUpdateRequest() {
        return buildUpdateRequest("Kouassi", "Yoann", "+2250712345678", "Yoann@Mail.CI", Role.USER);
    }

    // ------------------------------------------------------------------
    // Helper: builds a user "as it would be stored in the database", with
    // its wallet (id 10), the requested balance and the requested role.
    // ------------------------------------------------------------------
    private UserEntity buildUser(Long id, BigDecimal walletBalance, Role role) {
        WalletEntity wallet = new WalletEntity();
        wallet.setId(WALLET_ID);
        wallet.setBalance(walletBalance);

        UserEntity user = buildUserWithoutWallet(id, role);
        // attachWallet links both sides of the relation (user <-> wallet)
        user.attachWallet(wallet);
        return user;
    }

    private UserEntity buildUser(Long id, BigDecimal walletBalance) {
        return buildUser(id, walletBalance, Role.USER);
    }

    private UserEntity buildUserWithoutWallet(Long id, Role role) {
        return UserEntity.builder()
                .id(id)
                .lastName("Kouassi")
                .firstName("Yoann")
                .phoneNumber("+2250712345678")
                .email("yoann@mail.ci")
                .role(role)
                .createdAt(Instant.now())
                .build();
    }

    // ------------------------------------------------------------------
    // Helper: makes saveAndFlush() behave like JPA, i.e. return the received entity.
    // ------------------------------------------------------------------
    private void stubSaveAndFlushToReturnReceivedEntity() {
        when(userRepository.saveAndFlush(any(UserEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    // ------------------------------------------------------------------
    // Helper: the phone number and the email of the default request are free.
    // ------------------------------------------------------------------
    private void stubDefaultPhoneAndEmailAsAvailable() {
        when(userRepository.existsByPhoneNumber("+2250712345678")).thenReturn(false);
        when(userRepository.existsByEmail("yoann@mail.ci")).thenReturn(false);
    }

    // ==================================================================
    // READ
    // ==================================================================

    @Test
    @DisplayName("getById: returns the profile with the wallet id and the role")
    void getById_withExistingUser_shouldReturnUser() {
        // GIVEN
        when(userRepository.findById(EXISTING_USER_ID))
                .thenReturn(Optional.of(buildUser(EXISTING_USER_ID, BigDecimal.ZERO)));

        // WHEN
        UserResponse response = userService.getById(EXISTING_USER_ID);

        // THEN
        assertThat(response.id()).isEqualTo(EXISTING_USER_ID);
        assertThat(response.email()).isEqualTo("yoann@mail.ci");
        assertThat(response.role()).isEqualTo("USER");
        assertThat(response.walletId()).isEqualTo(WALLET_ID);
    }

    @Test
    @DisplayName("getById: throws ResourceNotFoundException when the id does not exist")
    void getById_withUnknownUser_shouldThrowResourceNotFound() {
        // GIVEN: Optional.empty() = "nothing found in the database"
        when(userRepository.findById(UNKNOWN_USER_ID)).thenReturn(Optional.empty());

        // WHEN / THEN
        assertThatThrownBy(() -> userService.getById(UNKNOWN_USER_ID))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    // ==================================================================
    // SEARCH (findAll with filters)
    // The repository receives: role, text term, phone term, pageable.
    // ==================================================================

    @Test
    @DisplayName("findAll: maps the page of entities to a page of DTOs")
    void findAll_withoutFilters_shouldMapEntityPageToDtoPage() {
        // GIVEN
        Pageable pageable = PageRequest.of(0, 10);
        when(userRepository.search(null, "", "%%", pageable)).thenReturn(
                new PageImpl<>(List.of(buildUser(EXISTING_USER_ID, BigDecimal.ZERO)), pageable, 1));

        // WHEN
        PageResponse<UserResponse> page = userService.findAll(null, null, pageable);

        // THEN
        assertThat(page.content()).hasSize(1);
        assertThat(page.content().get(0).id()).isEqualTo(EXISTING_USER_ID);
        assertThat(page.totalElements()).isEqualTo(1);
        assertThat(page.page()).isZero();
    }

    @Test
    @DisplayName("findAll: returns an empty page when there is no user")
    void findAll_withNoUser_shouldReturnEmptyPage() {
        // GIVEN
        Pageable pageable = PageRequest.of(0, 10);
        when(userRepository.search(null, "", "%%", pageable)).thenReturn(new PageImpl<>(List.of(), pageable, 0));

        // WHEN
        PageResponse<UserResponse> page = userService.findAll(null, null, pageable);

        // THEN
        assertThat(page.content()).isEmpty();
        assertThat(page.totalElements()).isZero();
    }

    @Test
    @DisplayName("findAll: a blank search term becomes an empty text term (no text filter)")
    void findAll_withBlankSearch_shouldUseEmptySearchTerm() {
        // GIVEN
        Pageable pageable = PageRequest.of(0, 20);
        when(userRepository.search(null, "", "%%", pageable)).thenReturn(new PageImpl<>(List.of(), pageable, 0));

        // WHEN
        userService.findAll("    ", null, pageable);

        // THEN
        verify(userRepository).search(null, "", "%%", pageable);
    }

    @Test
    @DisplayName("findAll: lowercases the text term, and keeps the phone term as typed")
    void findAll_withSearchTerm_shouldNormalizeTermForPartialMatch() {
        // GIVEN
        Pageable pageable = PageRequest.of(0, 20);
        when(userRepository.search(null, "%kouassi%", "%KoUassi%", pageable))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        // WHEN: the raw term has surrounding spaces and mixed case
        userService.findAll("  KoUassi  ", null, pageable);

        // THEN
        verify(userRepository).search(null, "%kouassi%", "%KoUassi%", pageable);
    }

    @Test
    @DisplayName("findAll: removes the spaces inside the phone term (07 12 34 => 071234)")
    void findAll_withSpacedPhoneSearch_shouldStripSpacesFromPhoneTerm() {
        // GIVEN
        Pageable pageable = PageRequest.of(0, 20);
        when(userRepository.search(null, "%07 12 34%", "%071234%", pageable))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        // WHEN
        userService.findAll("07 12 34", null, pageable);

        // THEN
        verify(userRepository).search(null, "%07 12 34%", "%071234%", pageable);
    }

    @Test
    @DisplayName("findAll: forwards the role filter to the repository")
    void findAll_withRoleFilter_shouldForwardRoleToRepository() {
        // GIVEN
        Pageable pageable = PageRequest.of(0, 20);
        when(userRepository.search(Role.ADMIN, "", "%%", pageable))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        // WHEN
        userService.findAll(null, Role.ADMIN, pageable);

        // THEN
        verify(userRepository).search(Role.ADMIN, "", "%%", pageable);
    }

    // ==================================================================
    // UPDATE
    // ==================================================================

    @Test
    @DisplayName("update: replaces all the fields, including the role (trimmed name, lowercase email)")
    void update_withValidRequest_shouldReplaceAllFields() {
        // GIVEN
        UserUpdateRequest request = buildUpdateRequest(" Traoré ", "Awa", "+2250505050505", "Awa@Mail.ci",
                Role.ADMIN);
        when(userRepository.findById(EXISTING_USER_ID))
                .thenReturn(Optional.of(buildUser(EXISTING_USER_ID, BigDecimal.ZERO)));
        // "AndIdNot" = "taken by ANOTHER user than the one being modified"
        when(userRepository.existsByPhoneNumberAndIdNot("+2250505050505", EXISTING_USER_ID)).thenReturn(false);
        when(userRepository.existsByEmailAndIdNot("awa@mail.ci", EXISTING_USER_ID)).thenReturn(false);

        // WHEN
        UserResponse response = userService.update(EXISTING_USER_ID, request, CURRENT_ADMIN_ID);

        // THEN
        assertThat(response.lastName()).isEqualTo("Traoré");
        assertThat(response.firstName()).isEqualTo("Awa");
        assertThat(response.phoneNumber()).isEqualTo("+2250505050505");
        assertThat(response.email()).isEqualTo("awa@mail.ci");
        assertThat(response.role()).isEqualTo("ADMIN");
    }

    @Test
    @DisplayName("update: a user can keep their own phone number and email")
    void update_withOwnPhoneAndEmail_shouldNotThrowDuplicate() {
        // GIVEN: the "AndIdNot" methods exclude the user themselves: they return false
        // even if it is their own number, so no duplicate error is raised.
        when(userRepository.findById(EXISTING_USER_ID))
                .thenReturn(Optional.of(buildUser(EXISTING_USER_ID, BigDecimal.ZERO)));
        when(userRepository.existsByPhoneNumberAndIdNot("+2250712345678", EXISTING_USER_ID)).thenReturn(false);
        when(userRepository.existsByEmailAndIdNot("yoann@mail.ci", EXISTING_USER_ID)).thenReturn(false);

        // WHEN
        UserResponse response = userService.update(EXISTING_USER_ID, buildDefaultUpdateRequest(), CURRENT_ADMIN_ID);

        // THEN
        assertThat(response.phoneNumber()).isEqualTo("+2250712345678");
    }

    @Test
    @DisplayName("update: rejects a phone number belonging to another user")
    void update_withPhoneUsedByAnotherUser_shouldThrowDuplicateResource() {
        // GIVEN
        when(userRepository.findById(EXISTING_USER_ID))
                .thenReturn(Optional.of(buildUser(EXISTING_USER_ID, BigDecimal.ZERO)));
        when(userRepository.existsByPhoneNumberAndIdNot("+2250712345678", EXISTING_USER_ID)).thenReturn(true);

        // WHEN / THEN
        assertThatThrownBy(() -> userService.update(EXISTING_USER_ID, buildDefaultUpdateRequest(), CURRENT_ADMIN_ID))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("téléphone");
    }

    @Test
    @DisplayName("update: rejects an email belonging to another user")
    void update_withEmailUsedByAnotherUser_shouldThrowDuplicateResource() {
        // GIVEN
        when(userRepository.findById(EXISTING_USER_ID))
                .thenReturn(Optional.of(buildUser(EXISTING_USER_ID, BigDecimal.ZERO)));
        when(userRepository.existsByPhoneNumberAndIdNot("+2250712345678", EXISTING_USER_ID)).thenReturn(false);
        when(userRepository.existsByEmailAndIdNot("yoann@mail.ci", EXISTING_USER_ID)).thenReturn(true);

        // WHEN / THEN
        assertThatThrownBy(() -> userService.update(EXISTING_USER_ID, buildDefaultUpdateRequest(), CURRENT_ADMIN_ID))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("email");
    }

    @Test
    @DisplayName("update: an admin cannot remove their own admin role")
    void update_whenAdminRemovesOwnAdminRole_shouldThrowBusinessRuleException() {
        // GIVEN: the admin (id 5) edits their own account and sets the role to USER.
        // The service checks the duplicates first, then this rule.
        when(userRepository.findById(CURRENT_ADMIN_ID))
                .thenReturn(Optional.of(buildUser(CURRENT_ADMIN_ID, BigDecimal.ZERO, Role.ADMIN)));
        when(userRepository.existsByPhoneNumberAndIdNot("+2250712345678", CURRENT_ADMIN_ID)).thenReturn(false);
        when(userRepository.existsByEmailAndIdNot("yoann@mail.ci", CURRENT_ADMIN_ID)).thenReturn(false);
        UserUpdateRequest demotionRequest = buildUpdateRequest("Kouassi", "Yoann", "+2250712345678",
                "yoann@mail.ci", Role.USER);

        // WHEN / THEN
        assertThatThrownBy(() -> userService.update(CURRENT_ADMIN_ID, demotionRequest, CURRENT_ADMIN_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("rôle administrateur");
    }

    @Test
    @DisplayName("update: an admin can edit their own account while keeping the ADMIN role")
    void update_whenAdminKeepsOwnAdminRole_shouldSucceed() {
        // GIVEN
        when(userRepository.findById(CURRENT_ADMIN_ID))
                .thenReturn(Optional.of(buildUser(CURRENT_ADMIN_ID, BigDecimal.ZERO, Role.ADMIN)));
        when(userRepository.existsByPhoneNumberAndIdNot("+2250712345678", CURRENT_ADMIN_ID)).thenReturn(false);
        when(userRepository.existsByEmailAndIdNot("yoann@mail.ci", CURRENT_ADMIN_ID)).thenReturn(false);
        UserUpdateRequest keepAdminRequest = buildUpdateRequest("Kouassi", "Yoann", "+2250712345678",
                "yoann@mail.ci", Role.ADMIN);

        // WHEN
        UserResponse response = userService.update(CURRENT_ADMIN_ID, keepAdminRequest, CURRENT_ADMIN_ID);

        // THEN
        assertThat(response.role()).isEqualTo("ADMIN");
    }

    @Test
    @DisplayName("update: an admin can change the role of ANOTHER user")
    void update_whenAdminChangesAnotherUserRole_shouldSucceed() {
        // GIVEN: user 1 is an admin, edited by the admin 5: allowed
        when(userRepository.findById(EXISTING_USER_ID))
                .thenReturn(Optional.of(buildUser(EXISTING_USER_ID, BigDecimal.ZERO, Role.ADMIN)));
        when(userRepository.existsByPhoneNumberAndIdNot("+2250712345678", EXISTING_USER_ID)).thenReturn(false);
        when(userRepository.existsByEmailAndIdNot("yoann@mail.ci", EXISTING_USER_ID)).thenReturn(false);
        UserUpdateRequest demotionRequest = buildUpdateRequest("Kouassi", "Yoann", "+2250712345678",
                "yoann@mail.ci", Role.USER);

        // WHEN
        UserResponse response = userService.update(EXISTING_USER_ID, demotionRequest, CURRENT_ADMIN_ID);

        // THEN
        assertThat(response.role()).isEqualTo("USER");
    }

    @Test
    @DisplayName("update: throws ResourceNotFoundException when the user does not exist")
    void update_withUnknownUser_shouldThrowResourceNotFound() {
        // GIVEN
        when(userRepository.findById(UNKNOWN_USER_ID)).thenReturn(Optional.empty());

        // WHEN / THEN
        assertThatThrownBy(() -> userService.update(UNKNOWN_USER_ID, buildDefaultUpdateRequest(), CURRENT_ADMIN_ID))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ==================================================================
    // DELETE
    // ==================================================================

    @Test
    @DisplayName("delete: removes the user when the balance is 0")
    void delete_withEmptyWallet_shouldDeleteUser() {
        UserEntity user = buildUser(EXISTING_USER_ID, BigDecimal.ZERO);
        when(userRepository.findById(EXISTING_USER_ID)).thenReturn(Optional.of(user));

        userService.delete(EXISTING_USER_ID, CURRENT_ADMIN_ID);

        verify(userRepository).delete(user);
    }

    @Test
    @DisplayName("delete: removes a user that has no wallet (nothing to check)")
    void delete_withUserWithoutWallet_shouldDeleteUser() {
        // GIVEN
        UserEntity userWithoutWallet = buildUserWithoutWallet(EXISTING_USER_ID, Role.USER);
        when(userRepository.findById(EXISTING_USER_ID)).thenReturn(Optional.of(userWithoutWallet));

        // WHEN
        userService.delete(EXISTING_USER_ID, CURRENT_ADMIN_ID);

        // THEN
        verify(userRepository).delete(userWithoutWallet);
    }

    @Test
    @DisplayName("delete: refuses when the balance is positive")
    void delete_withPositiveBalance_shouldThrowBusinessRuleException() {
        // GIVEN
        when(userRepository.findById(EXISTING_USER_ID))
                .thenReturn(Optional.of(buildUser(EXISTING_USER_ID, new BigDecimal("500"))));

        // WHEN / THEN
        assertThatThrownBy(() -> userService.delete(EXISTING_USER_ID, CURRENT_ADMIN_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("500");

        verify(userRepository, never()).delete(any());

    }


    @Test
    @DisplayName("delete: an admin cannot delete their own account (rejected before any database access)")
    void delete_whenAdminDeletesOwnAccount_shouldThrowBusinessRuleException() {
        // WHEN / THEN: the service compares the ids first, so no stubbing is needed
        assertThatThrownBy(() -> userService.delete(CURRENT_ADMIN_ID, CURRENT_ADMIN_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("propre compte");

    }

    @Test
    @DisplayName("delete: throws ResourceNotFoundException when the user does not exist")
    void delete_withUnknownUser_shouldThrowResourceNotFound() {
        // GIVEN
        when(userRepository.findById(UNKNOWN_USER_ID)).thenReturn(Optional.empty());

        // WHEN / THEN
        assertThatThrownBy(() -> userService.delete(UNKNOWN_USER_ID, CURRENT_ADMIN_ID))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(userRepository, never()).delete(any());
    }

    // ==================================================================
    // KEYCLOAK SYNC
    // ==================================================================

    @Test
    @DisplayName("update: a role change is propagated to Keycloak")
    void update_whenRoleChanges_shouldSyncKeycloak() {
        UserEntity user = buildUser(5L, BigDecimal.ZERO, Role.USER);
        user.setKeycloakId("kc-5");
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));

        userService.update(5L, buildUpdateRequest("Kouassi", "Yoann", "+2250712345678", "yoann@mail.ci", Role.ADMIN), 1L);

        verify(keycloak).updateUser("kc-5", 5L, "+2250712345678", "yoann@mail.ci");
        verify(keycloak).replaceRole("kc-5", Role.ADMIN);
    }

    @Test
    @DisplayName("delete: the Keycloak account is deleted with the user")
    void delete_shouldDeleteKeycloakAccount() {
        UserEntity user = buildUser(5L, BigDecimal.ZERO);
        user.setKeycloakId("kc-5");
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));

        userService.delete(5L, 1L);

        verify(keycloak).deleteUser("kc-5");
    }
}

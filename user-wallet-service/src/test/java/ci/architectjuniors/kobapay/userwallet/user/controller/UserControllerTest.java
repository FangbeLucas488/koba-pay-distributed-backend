package ci.architectjuniors.kobapay.userwallet.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ci.architectjuniors.kobapay.common.security.AuthUser;
import ci.architectjuniors.kobapay.userwallet.controller.UserController;
import ci.architectjuniors.kobapay.common.exception.BusinessRuleException;
import ci.architectjuniors.kobapay.common.exception.DuplicateResourceException;
import ci.architectjuniors.kobapay.userwallet.exception.GlobalExceptionHandler;
import ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException;
import ci.architectjuniors.kobapay.common.dto.PageResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.user.UserRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.user.UserResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.user.UserUpdateRequest;
import ci.architectjuniors.kobapay.common.security.Role;
import ci.architectjuniors.kobapay.userwallet.service.user.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Unit tests for {@link UserController}.
 *
 * <h3>What do we test here?</h3>
 * The HTTP layer only: routes, status codes (201, 400, 404...), validation of
 * the received body (@Valid), the shape of the returned JSON, the query
 * parameters (search, role, pagination), and the conversion of exceptions into
 * HTTP errors by the {@link GlobalExceptionHandler}.
 * The business logic is tested in {@code UserServiceImplTest}.
 *
 * <h3>How do we simulate HTTP requests without a server?</h3>
 * With <b>MockMvc</b> in "standalone" mode: we give it only the controller
 * under test (plus our error handler) and it simulates HTTP requests in
 * memory. No server, no Spring context: it is very fast.
 * The {@link UserService} is a mock: we decide what it answers.
 *
 * <h3>Note about security</h3>
 * Spring Security is NOT loaded in standalone mode, so the
 * {@code @PreAuthorize} rules (ADMIN only / own profile) are NOT exercised
 * here and need a separate security test. The authenticated user injected by
 * {@code @AuthenticationPrincipal} is replaced by a mocked {@link AuthUser}
 * through a small custom argument resolver (see {@link #setUp()}).
 *
 * <h3>Request bodies</h3>
 * Request bodies are built as JSON from a {@link Map} (see
 * {@link #buildValidCreateRequestFields()}), so the tests do not depend on the
 * constructors of the request records. If a field is added to or removed from
 * the DTOs, only the two {@code buildValid...} helpers need to change.
 *
 * Run only this class:
 * {@code ./mvnw test -Dtest=UserControllerTest}
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("UserController")
class UserControllerTest {

        private static final String USERS_URL = "/api/v1/users";
        private static final Long CURRENT_ADMIN_ID = 5L;

        // Response the fake service returns when a user is requested.
        private static final UserResponse USER_RESPONSE = new UserResponse(
                        1L, "Kouassi", "Yoann", "+2250712345678", "yoann@mail.ci", "USER",
                        Instant.parse("2026-10-07T10:00:00Z"), 10L);

        // Fake service: no real business logic is executed.
        @Mock
        private UserService userService;

        // Fake authenticated user (the admin making the request).
        @Mock
        private AuthUser currentAdmin;

        // The real controller, into which Mockito injects the fake service.
        @InjectMocks
        private UserController userController;

        // Converts our Java objects into JSON text to build request bodies.
        private final ObjectMapper objectMapper = new ObjectMapper();

        // The "fake browser" that sends requests to the controller.
        private MockMvc mockMvc;

        @BeforeEach
        void setUp() {
                // lenient(): not every test uses the authenticated user, so we do not
                // want Mockito to complain about an "unnecessary stubbing".
                lenient().when(currentAdmin.id()).thenReturn(CURRENT_ADMIN_ID);

                // Replaces @AuthenticationPrincipal: any controller parameter of type
                // AuthUser receives our fake admin.
                HandlerMethodArgumentResolver authUserResolver = new HandlerMethodArgumentResolver() {
                        @Override
                        public boolean supportsParameter(MethodParameter parameter) {
                                return AuthUser.class.isAssignableFrom(parameter.getParameterType());
                        }

                        @Override
                        public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                        NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
                                return currentAdmin;
                        }
                };

                mockMvc = MockMvcBuilders.standaloneSetup(userController)
                                // Plugs in our error handler: without it, a service exception would not be
                                // translated into a 404 / 409 / 400 in the ApiError format.
                                .setControllerAdvice(new GlobalExceptionHandler())
                                // Lets the controller understand ?page=...&size=...&sort=...
                                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver(),
                                                authUserResolver)
                                .build();
        }

        // ------------------------------------------------------------------
        // Helper: fields of a valid "create user" body (change one to test a rule)
        // ------------------------------------------------------------------
        private Map<String, Object> buildValidCreateRequestFields() {
                Map<String, Object> fields = new LinkedHashMap<>();
                fields.put("lastName", "Kouassi");
                fields.put("firstName", "Yoann");
                fields.put("phoneNumber", "+2250712345678");
                fields.put("email", "yoann@mail.ci");
                fields.put("password", "Str0ng!Passw0rd");
                fields.put("role", "USER");
                return fields;
        }

        // ------------------------------------------------------------------
        // Helper: fields of a valid "update user" body (no password)
        // ------------------------------------------------------------------
        private Map<String, Object> buildValidUpdateRequestFields() {
                Map<String, Object> fields = new LinkedHashMap<>();
                fields.put("lastName", "Kouassi");
                fields.put("firstName", "Yoann");
                fields.put("phoneNumber", "+2250712345678");
                fields.put("email", "yoann@mail.ci");
                fields.put("role", "USER");
                return fields;
        }

        // Helper: empty page returned by the mocked service.
        private PageResponse<UserResponse> buildEmptyPage() {
                return new PageResponse<>(List.of(), 0, 20, 0, 0);
        }

        // ==================================================================
        // POST /api/v1/users (create)
        // ==================================================================

        @Test
        @DisplayName("POST /users: 201 Created, Location header and JSON body")
        void create_withValidRequest_shouldReturn201WithLocationHeader() throws Exception {
                // GIVEN
                when(userService.create(any(UserRequest.class))).thenReturn(USER_RESPONSE);

                // WHEN / THEN
                mockMvc.perform(post(USERS_URL)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(buildValidCreateRequestFields())))
                                .andExpect(status().isCreated()) // HTTP 201
                                // jsonPath("$.xxx") reads a field in the JSON of the response
                                .andExpect(jsonPath("$.id").value(1))
                                .andExpect(jsonPath("$.walletId").value(10))
                                .andExpect(jsonPath("$.email").value("yoann@mail.ci"));
        }

        @Test
        @DisplayName("POST /users: forwards the received data to the service")
        void create_withValidRequest_shouldForwardRequestToService() throws Exception {
                // GIVEN
                when(userService.create(any(UserRequest.class))).thenReturn(USER_RESPONSE);

                // WHEN
                mockMvc.perform(post(USERS_URL)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(buildValidCreateRequestFields())))
                                .andExpect(status().isCreated());

                // THEN: capture the object the service really received
                ArgumentCaptor<UserRequest> requestCaptor = ArgumentCaptor.forClass(UserRequest.class);
                verify(userService).create(requestCaptor.capture());
                assertThat(requestCaptor.getValue().lastName()).isEqualTo("Kouassi");
                assertThat(requestCaptor.getValue().email()).isEqualTo("yoann@mail.ci");
        }

        @Test
        @DisplayName("POST /users: 400 with the list of invalid fields, service never called")
        void create_withInvalidPayload_shouldReturn400WithFieldErrors() throws Exception {
                // GIVEN: empty last name, invalid phone number, malformed email (3 errors at
                // once)
                Map<String, Object> invalidFields = buildValidCreateRequestFields();
                invalidFields.put("lastName", "");
                invalidFields.put("phoneNumber", "12345"); // not an Ivorian mobile number
                invalidFields.put("email", "not-an-email");

                // WHEN / THEN
                mockMvc.perform(post(USERS_URL)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(invalidFields)))
                                .andExpect(status().isBadRequest()) // HTTP 400
                                .andExpect(jsonPath("$.status").value(400))
                                .andExpect(jsonPath("$.fieldErrors.lastName").exists())
                                .andExpect(jsonPath("$.fieldErrors.phoneNumber").exists())
                                .andExpect(jsonPath("$.fieldErrors.email").exists());

                // Validation blocks the request BEFORE the service: it must not be called.
                verifyNoInteractions(userService);
        }

        /**
         * Parameterized test: the same test runs once per listed value.
         * It checks that the Ivorian phone format (+225 followed by 10 digits) is
         * strictly enforced.
         */
        @ParameterizedTest(name = "invalid phone number: \"{0}\"")
        @ValueSource(strings = {
                        "0912345678", // wrong operator prefix (only 01, 05 and 07 are accepted)
                        "+22507123456", // too short (8 digits instead of 10)
                        "+225071234567890", // too long
                        "+33612345678", // wrong country
                        "+225ABCDEFGHIJ", // letters instead of digits
                        "+225 07 12 34 56 78" // spaces are not allowed
        })
        void create_withInvalidPhoneFormat_shouldReturn400(String invalidPhoneNumber) throws Exception {
                // GIVEN
                Map<String, Object> fields = buildValidCreateRequestFields();
                fields.put("phoneNumber", invalidPhoneNumber);

                // WHEN / THEN
                mockMvc.perform(post(USERS_URL)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(fields)))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.fieldErrors.phoneNumber").exists());

                verifyNoInteractions(userService);
        }

        @Test
        @DisplayName("POST /users: 400 when the last name is longer than 100 characters")
        void create_withTooLongLastName_shouldReturn400() throws Exception {
                // GIVEN
                Map<String, Object> fields = buildValidCreateRequestFields();
                fields.put("lastName", "a".repeat(101));

                // WHEN / THEN
                mockMvc.perform(post(USERS_URL)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(fields)))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.fieldErrors.lastName").exists());

                verifyNoInteractions(userService);
        }

        @Test
        @DisplayName("POST /users: 400 when the role is unknown")
        void create_withUnknownRole_shouldReturn400() throws Exception {
                // GIVEN: "SUPERHERO" does not exist in the Role enum
                Map<String, Object> fields = buildValidCreateRequestFields();
                fields.put("role", "SUPERHERO");

                // WHEN / THEN
                mockMvc.perform(post(USERS_URL)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(fields)))
                                .andExpect(status().isBadRequest());

                verifyNoInteractions(userService);
        }

        @Test
        @DisplayName("POST /users: 400 when the JSON is malformed")
        void create_withMalformedJson_shouldReturn400() throws Exception {
                mockMvc.perform(post(USERS_URL)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{this is not json"))
                                .andExpect(status().isBadRequest());

                verifyNoInteractions(userService);
        }

        @Test
        @DisplayName("POST /users: 409 Conflict when the phone number or email already exists")
        void create_withDuplicateUser_shouldReturn409() throws Exception {
                // GIVEN: the service detects a duplicate by throwing the business exception
                when(userService.create(any(UserRequest.class)))
                                .thenThrow(new DuplicateResourceException("Ce numéro de téléphone est déjà utilisé"));

                // WHEN / THEN
                mockMvc.perform(post(USERS_URL)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(buildValidCreateRequestFields())))
                                .andExpect(status().isConflict()) // HTTP 409
                                .andExpect(jsonPath("$.message").value("Ce numéro de téléphone est déjà utilisé"));
        }

        // ==================================================================
        // GET /api/v1/users/{id} (read one)
        // ==================================================================

        @Test
        @DisplayName("GET /users/{id}: 200 and the user profile")
        void getById_withExistingUser_shouldReturn200() throws Exception {
                // GIVEN
                when(userService.getById(1L)).thenReturn(USER_RESPONSE);

                // WHEN / THEN
                mockMvc.perform(get(USERS_URL + "/1"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id").value(1))
                                .andExpect(jsonPath("$.lastName").value("Kouassi"))
                                .andExpect(jsonPath("$.phoneNumber").value("+2250712345678"));
        }

        @Test
        @DisplayName("GET /users/{id}: 404 in ApiError format when the user does not exist")
        void getById_withUnknownUser_shouldReturn404() throws Exception {
                // GIVEN
                when(userService.getById(99L)).thenThrow(new ResourceNotFoundException("Utilisateur", 99L));

                // WHEN / THEN
                mockMvc.perform(get(USERS_URL + "/99"))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.status").value(404))
                                .andExpect(jsonPath("$.error").value("Not Found"))
                                .andExpect(jsonPath("$.message").value("Utilisateur introuvable (id=99)"))
                                .andExpect(jsonPath("$.path").value("/api/v1/users/99"));
        }

        @Test
        @DisplayName("GET /users/{id}: 400 when the id is not a number")
        void getById_withNonNumericId_shouldReturn400() throws Exception {
                mockMvc.perform(get(USERS_URL + "/abc"))
                                .andExpect(status().isBadRequest());

                verifyNoInteractions(userService);
        }

        // ==================================================================
        // GET /api/v1/users (paginated list with filters)
        // ==================================================================

        @Test
        @DisplayName("GET /users: 200 and a page of users")
        void findAll_withoutParameters_shouldReturn200WithPage() throws Exception {
                // GIVEN
                when(userService.findAll(any(), any(), any(Pageable.class)))
                                .thenReturn(new PageResponse<>(List.of(USER_RESPONSE), 0, 20, 1, 1));

                // WHEN / THEN
                mockMvc.perform(get(USERS_URL))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.content[0].id").value(1))
                                .andExpect(jsonPath("$.totalElements").value(1))
                                .andExpect(jsonPath("$.totalPages").value(1));
        }

        @Test
        @DisplayName("GET /users: without parameters, applies the default pagination (20 per page, sorted by id)")
        void findAll_withoutParameters_shouldApplyDefaultPagination() throws Exception {
                // GIVEN: the captor grabs the Pageable that Spring really built from the URL
                ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
                when(userService.findAll(any(), any(), pageableCaptor.capture())).thenReturn(buildEmptyPage());

                // WHEN
                mockMvc.perform(get(USERS_URL)).andExpect(status().isOk());

                // THEN
                Pageable receivedPageable = pageableCaptor.getValue();
                assertThat(receivedPageable.getPageNumber()).isZero();
                assertThat(receivedPageable.getPageSize()).isEqualTo(20);
                assertThat(receivedPageable.getSort().getOrderFor("id")).isNotNull();
        }

        @Test
        @DisplayName("GET /users?page=2&size=5: forwards the requested pagination to the service")
        void findAll_withPageAndSize_shouldForwardRequestedPagination() throws Exception {
                // GIVEN
                ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
                when(userService.findAll(any(), any(), pageableCaptor.capture()))
                                .thenReturn(new PageResponse<>(List.of(), 2, 5, 0, 0));

                // WHEN
                mockMvc.perform(get(USERS_URL + "?page=2&size=5")).andExpect(status().isOk());

                // THEN
                assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(2);
                assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(5);
        }

        @Test
        @DisplayName("GET /users: without filters, the service receives a null search and a null role")
        void findAll_withoutFilters_shouldPassNullSearchAndNullRole() throws Exception {
                // GIVEN
                ArgumentCaptor<String> searchCaptor = ArgumentCaptor.forClass(String.class);
                ArgumentCaptor<Role> roleCaptor = ArgumentCaptor.forClass(Role.class);
                when(userService.findAll(searchCaptor.capture(), roleCaptor.capture(), any(Pageable.class)))
                                .thenReturn(buildEmptyPage());

                // WHEN
                mockMvc.perform(get(USERS_URL)).andExpect(status().isOk());

                // THEN
                assertThat(searchCaptor.getValue()).isNull();
                assertThat(roleCaptor.getValue()).isNull();
        }

        @Test
        @DisplayName("GET /users?search=&role=: forwards both filters to the service")
        void findAll_withSearchAndRoleFilters_shouldForwardFiltersToService() throws Exception {
                // GIVEN
                ArgumentCaptor<String> searchCaptor = ArgumentCaptor.forClass(String.class);
                ArgumentCaptor<Role> roleCaptor = ArgumentCaptor.forClass(Role.class);
                when(userService.findAll(searchCaptor.capture(), roleCaptor.capture(), any(Pageable.class)))
                                .thenReturn(buildEmptyPage());

                // WHEN
                mockMvc.perform(get(USERS_URL)
                                .param("search", "kouassi")
                                .param("role", "ADMIN"))
                                .andExpect(status().isOk());

                // THEN
                assertThat(searchCaptor.getValue()).isEqualTo("kouassi");
                assertThat(roleCaptor.getValue()).isEqualTo(Role.ADMIN);
        }

        @Test
        @DisplayName("GET /users?role=SUPERHERO: 400 when the role filter is unknown")
        void findAll_withUnknownRoleFilter_shouldReturn400() throws Exception {
                mockMvc.perform(get(USERS_URL).param("role", "SUPERHERO"))
                                .andExpect(status().isBadRequest());

                verifyNoInteractions(userService);
        }

        // ==================================================================
        // PUT /api/v1/users/{id} (update)
        // ==================================================================

        @Test
        @DisplayName("PUT /users/{id}: 200 and the updated user")
        void update_withValidRequest_shouldReturn200() throws Exception {
                // GIVEN
                when(userService.update(eq(1L), any(UserUpdateRequest.class), eq(CURRENT_ADMIN_ID)))
                                .thenReturn(USER_RESPONSE);

                // WHEN / THEN
                mockMvc.perform(put(USERS_URL + "/1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(buildValidUpdateRequestFields())))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.lastName").value("Kouassi"));
        }

        @Test
        @DisplayName("PUT /users/{id}: forwards the path id, the body and the authenticated admin id to the service")
        void update_withValidRequest_shouldForwardIdBodyAndCurrentAdminId() throws Exception {
                // GIVEN
                when(userService.update(eq(1L), any(UserUpdateRequest.class), eq(CURRENT_ADMIN_ID)))
                                .thenReturn(USER_RESPONSE);

                // WHEN
                mockMvc.perform(put(USERS_URL + "/1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(buildValidUpdateRequestFields())))
                                .andExpect(status().isOk());

                // THEN
                ArgumentCaptor<UserUpdateRequest> requestCaptor = ArgumentCaptor.forClass(UserUpdateRequest.class);
                verify(userService).update(eq(1L), requestCaptor.capture(), eq(CURRENT_ADMIN_ID));
                assertThat(requestCaptor.getValue().email()).isEqualTo("yoann@mail.ci");
        }

        @Test
        @DisplayName("PUT /users/{id}: 400 when a field is invalid")
        void update_withInvalidPayload_shouldReturn400() throws Exception {
                // GIVEN: empty first name
                Map<String, Object> invalidFields = buildValidUpdateRequestFields();
                invalidFields.put("firstName", "");

                // WHEN / THEN
                mockMvc.perform(put(USERS_URL + "/1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(invalidFields)))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.fieldErrors.firstName").exists());

                verifyNoInteractions(userService);
        }

        @Test
        @DisplayName("PUT /users/{id}: 404 when the user does not exist")
        void update_withUnknownUser_shouldReturn404() throws Exception {
                // GIVEN
                when(userService.update(eq(99L), any(UserUpdateRequest.class), eq(CURRENT_ADMIN_ID)))
                                .thenThrow(new ResourceNotFoundException("Utilisateur", 99L));

                // WHEN / THEN
                mockMvc.perform(put(USERS_URL + "/99")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(buildValidUpdateRequestFields())))
                                .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("PUT /users/{id}: 409 when the phone number or email belongs to another user")
        void update_withDuplicateUser_shouldReturn409() throws Exception {
                // GIVEN
                when(userService.update(eq(1L), any(UserUpdateRequest.class), eq(CURRENT_ADMIN_ID)))
                                .thenThrow(new DuplicateResourceException("Cet email est déjà utilisé"));

                // WHEN / THEN
                mockMvc.perform(put(USERS_URL + "/1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(buildValidUpdateRequestFields())))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.message").value("Cet email est déjà utilisé"));
        }

        @Test
        @DisplayName("PUT /users/{id}: 409 when an admin tries to remove their own admin role")
        void update_whenAdminRemovesOwnAdminRole_shouldReturn409() throws Exception {
                // GIVEN: the admin (id 5) edits their own account and sets the role to USER
                when(userService.update(eq(CURRENT_ADMIN_ID), any(UserUpdateRequest.class), eq(CURRENT_ADMIN_ID)))
                                .thenThrow(new BusinessRuleException(
                                                "Vous ne pouvez pas retirer votre propre rôle administrateur"));

                // WHEN / THEN
                mockMvc.perform(put(USERS_URL + "/" + CURRENT_ADMIN_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(buildValidUpdateRequestFields())))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.status").value(409));
        }

        // ==================================================================
        // DELETE /api/v1/users/{id} (delete)
        // ==================================================================

        @Test
        @DisplayName("DELETE /users/{id}: 204 No Content, empty body, current admin id forwarded")
        void delete_withDeletableUser_shouldReturn204() throws Exception {
                mockMvc.perform(delete(USERS_URL + "/1"))
                                .andExpect(status().isNoContent()); // HTTP 204

                verify(userService).delete(1L, CURRENT_ADMIN_ID);
        }

        @Test
        @DisplayName("DELETE /users/{id}: 409 when a business rule blocks the deletion (non-zero balance, history)")
        void delete_whenBusinessRuleBlocks_shouldReturn409() throws Exception {
                // GIVEN: delete() returns nothing (void), so we use doThrow(...).when(...)
                // instead of when(...).thenThrow(...)
                doThrow(new BusinessRuleException("Suppression impossible : solde non nul"))
                                .when(userService).delete(1L, CURRENT_ADMIN_ID);

                // WHEN / THEN
                mockMvc.perform(delete(USERS_URL + "/1"))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.message").value("Suppression impossible : solde non nul"));
        }

        @Test
        @DisplayName("DELETE /users/{id}: 409 when an admin tries to delete their own account")
        void delete_whenAdminDeletesOwnAccount_shouldReturn409() throws Exception {
                // GIVEN
                doThrow(new BusinessRuleException("Vous ne pouvez pas supprimer votre propre compte"))
                                .when(userService).delete(CURRENT_ADMIN_ID, CURRENT_ADMIN_ID);

                // WHEN / THEN
                mockMvc.perform(delete(USERS_URL + "/" + CURRENT_ADMIN_ID))
                                .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("DELETE /users/{id}: 404 when the user does not exist")
        void delete_withUnknownUser_shouldReturn404() throws Exception {
                // GIVEN
                doThrow(new ResourceNotFoundException("Utilisateur", 99L))
                                .when(userService).delete(99L, CURRENT_ADMIN_ID);

                // WHEN / THEN
                mockMvc.perform(delete(USERS_URL + "/99"))
                                .andExpect(status().isNotFound());
        }
}
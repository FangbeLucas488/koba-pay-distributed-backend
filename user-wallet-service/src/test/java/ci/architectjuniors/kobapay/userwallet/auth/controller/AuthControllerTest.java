package ci.architectjuniors.kobapay.userwallet.auth.controller;

import ci.architectjuniors.kobapay.common.exception.DuplicateResourceException;
import ci.architectjuniors.kobapay.common.exception.TooManyAttemptsException;
import ci.architectjuniors.kobapay.userwallet.controller.AuthController;
import ci.architectjuniors.kobapay.userwallet.exception.InvalidCredentialsException;
import ci.architectjuniors.kobapay.userwallet.exception.InvalidRefreshTokenException;
import ci.architectjuniors.kobapay.userwallet.model.dto.auth.AuthResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.auth.LoginRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.auth.RefreshRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.auth.RegisterRequest;
import ci.architectjuniors.kobapay.userwallet.service.auth.AuthService;
import ci.architectjuniors.kobapay.userwallet.service.user.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tests for the HTTP layer of AuthController (request validation, status codes,
 * JSON format).
 *
 * The service is mocked: business logic is NOT tested here.
 */
@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false) // Security filters are disabled here; security is tested in
                                          // WalletControllerSecurityTest.
class AuthControllerTest {

        @Autowired
        MockMvc mvc;

        @Autowired
        JsonMapper objectMapper;

        @MockitoBean
        AuthService authService;

        @MockitoBean
        UserService userService;

        private static RegisterRequest register(
                        String lastName,
                        String phone,
                        String email,
                        String password) {
                return new RegisterRequest(lastName, "Yoann", phone, email, password);
        }

        private String json(Object o) throws Exception {
                return objectMapper.writeValueAsString(o);
        }

        private void postRegister(RegisterRequest request) throws Exception {
                mvc.perform(post("/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(request)))
                                .andExpect(status().isBadRequest());

                verifyNoInteractions(authService);
        }

        // ---------- Register ----------

        @Test
        void register_valid_returns201WithTokens() throws Exception {
                when(authService.register(any()))
                                .thenReturn(new AuthResponse("jwt", "Bearer", 3600, null, "refresh"));

                mvc.perform(post("/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(register(
                                                "Emmanuel",
                                                "0701020304",
                                                "yoann@kobapay.ci",
                                                "Secret123"))))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.accessToken").value("jwt"))
                                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                                .andExpect(jsonPath("$.refreshToken").value("refresh"));
        }

        @Test
        void register_duplicate_returns409() throws Exception {
                when(authService.register(any()))
                                .thenThrow(new DuplicateResourceException("Cet email est déjà utilisé"));

                mvc.perform(post("/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(register(
                                                "Emmanuel",
                                                "0701020304",
                                                "yoann@kobapay.ci",
                                                "Secret123"))))
                                .andExpect(status().isConflict());
        }

        @ParameterizedTest
        @ValueSource(strings = { "short1A", "onlyletters", "12345678", "Accentué123é" })
        void register_weakOrInvalidPassword_returns400(String password) throws Exception {
                postRegister(register("Emmanuel", "0701020304", "yoann@kobapay.ci", password));
        }

        @Test
        void register_passwordTooLong_returns400() throws Exception {
                postRegister(register(
                                "Emmanuel",
                                "0701020304",
                                "yoann@kobapay.ci",
                                "a1".repeat(33)));
        }

        @ParameterizedTest
        @ValueSource(strings = { "0201020304", "070102030", "+22507010203045", "abc", "07 01 02 03 04" })
        void register_invalidPhone_returns400(String phone) throws Exception {
                postRegister(register("Emmanuel", phone, "yoann@kobapay.ci", "Secret123"));
        }

        @ParameterizedTest
        @ValueSource(strings = { "pas-un-email", "a@b", "a b@c.ci", "@kobapay.ci" })
        void register_invalidEmail_returns400(String email) throws Exception {
                postRegister(register("Emmanuel", "0701020304", email, "Secret123"));
        }

        @ParameterizedTest
        @ValueSource(strings = {
                        "<script>alert(1)</script>",
                        "Robert'); DROP TABLE users;--",
                        "",
                        "  ",
                        "123"
        })
        void register_invalidName_returns400(String name) throws Exception {
                postRegister(register(name, "0701020304", "yoann@kobapay.ci", "Secret123"));
        }

        @Test
        void register_malformedJson_returns400() throws Exception {
                mvc.perform(post("/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{pas du json"))
                                .andExpect(status().isBadRequest());
        }

        // Login, refresh and logout are handled by Keycloak now: their endpoints are
        // commented out in AuthController.
        // // ---------- Login ----------

        // @Test
        // void login_valid_returns200WithTokens() throws Exception {
        // when(authService.login(any()))
        // .thenReturn(new AuthResponse("jwt", "Bearer", 3600, null, "refresh"));

        // mvc.perform(post("/auth/login")
        // .contentType(MediaType.APPLICATION_JSON)
        // .content(json(new LoginRequest("0701020304", "Secret123"))))
        // .andExpect(status().isOk())
        // .andExpect(jsonPath("$.accessToken").value("jwt"))
        // .andExpect(jsonPath("$.refreshToken").value("refresh"));
        // }

        // @Test
        // void login_blankFields_returns400() throws Exception {
        // mvc.perform(post("/auth/login")
        // .contentType(MediaType.APPLICATION_JSON)
        // .content(json(new LoginRequest("", ""))))
        // .andExpect(status().isBadRequest());

        // verifyNoInteractions(authService);
        // }

        // @Test
        // void login_invalidCredentials_returns401() throws Exception {
        // when(authService.login(any()))
        // .thenThrow(new InvalidCredentialsException());

        // mvc.perform(post("/auth/login")
        // .contentType(MediaType.APPLICATION_JSON)
        // .content(json(new LoginRequest("0701020304", "Mauvais123"))))
        // .andExpect(status().isUnauthorized());
        // }

        // @Test
        // void login_locked_returns429WithRetryAfter() throws Exception {
        // when(authService.login(any()))
        // .thenThrow(new TooManyAttemptsException());

        // mvc.perform(post("/auth/login")
        // .contentType(MediaType.APPLICATION_JSON)
        // .content(json(new LoginRequest("0701020304", "Secret123"))))
        // .andExpect(status().isTooManyRequests())
        // .andExpect(header().string("Retry-After", "900"));
        // }

        // // ---------- Refresh ----------

        // @Test
        // void refresh_valid_returns200WithNewTokens() throws Exception {
        // when(authService.refresh(any()))
        // .thenReturn(new AuthResponse("newJwt", "Bearer", 3600, null, "newRefresh"));

        // mvc.perform(post("/auth/refresh")
        // .contentType(MediaType.APPLICATION_JSON)
        // .content(json(new RefreshRequest("abc"))))
        // .andExpect(status().isOk())
        // .andExpect(jsonPath("$.accessToken").value("newJwt"))
        // .andExpect(jsonPath("$.refreshToken").value("newRefresh"));
        // }

        // @Test
        // void refresh_invalidToken_returns401() throws Exception {
        // when(authService.refresh(any()))
        // .thenThrow(new InvalidRefreshTokenException());

        // mvc.perform(post("/auth/refresh")
        // .contentType(MediaType.APPLICATION_JSON)
        // .content(json(new RefreshRequest("perime"))))
        // .andExpect(status().isUnauthorized());
        // }

        // @Test
        // void refresh_blankToken_returns400() throws Exception {
        // mvc.perform(post("/auth/refresh")
        // .contentType(MediaType.APPLICATION_JSON)
        // .content(json(new RefreshRequest(""))))
        // .andExpect(status().isBadRequest());

        // verifyNoInteractions(authService);
        // }

        // // ---------- Logout ----------

        // @Test
        // void logout_valid_returns204AndRevokesSession() throws Exception {
        // mvc.perform(post("/auth/logout")
        // .contentType(MediaType.APPLICATION_JSON)
        // .content(json(new RefreshRequest("abc"))))
        // .andExpect(status().isNoContent());

        // verify(authService).logout("abc");
        // }

        // @Test
        // void logout_blankToken_returns400() throws Exception {
        // mvc.perform(post("/auth/logout")
        // .contentType(MediaType.APPLICATION_JSON)
        // .content(json(new RefreshRequest(""))))
        // .andExpect(status().isBadRequest());

        // verifyNoInteractions(authService);
        // }
}
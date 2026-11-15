package ci.architectjuniors.kobapay.userwallet.auth.controller;

import ci.architectjuniors.kobapay.common.security.KeycloakJwtAuthenticationConverter;
import ci.architectjuniors.kobapay.common.security.Role;
import ci.architectjuniors.kobapay.common.security.SecurityErrorHandler;
import ci.architectjuniors.kobapay.userwallet.configuration.SecurityConfig;
import ci.architectjuniors.kobapay.userwallet.controller.AuthController;
import ci.architectjuniors.kobapay.userwallet.service.auth.AuthService;
import ci.architectjuniors.kobapay.userwallet.service.user.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static ci.architectjuniors.kobapay.userwallet.support.TestTokens.user;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Register, login, refresh and logout are public (even with a stale token); /me
 * needs a valid token.
 */
@WebMvcTest(AuthController.class)
@Import({ SecurityConfig.class, KeycloakJwtAuthenticationConverter.class, SecurityErrorHandler.class })
class AuthControllerSecurityTest {

    // private static final String REFRESH_BODY = "{\"refreshToken\":
    // \"some-refresh-token\"}";

    @Autowired
    MockMvc mvc;
    @MockitoBean
    AuthService authService;
    @MockitoBean
    UserService userService;
    @MockitoBean
    JwtDecoder jwtDecoder;

    // Login, refresh and logout are handled by Keycloak now: their endpoints are
    // commented out in AuthController.
    // @Test
    // void refresh_isPublic_evenWithAnExpiredAccessToken() throws Exception {
    // when(jwtDecoder.decode("expired")).thenThrow(new BadJwtException("expired"));

    // mvc.perform(post("/auth/refresh").header("Authorization", "Bearer expired")
    // .contentType(MediaType.APPLICATION_JSON).content(REFRESH_BODY))
    // .andExpect(status().isOk());
    // }

    // @Test
    // void logout_isPublic() throws Exception {
    // mvc.perform(post("/auth/logout").contentType(MediaType.APPLICATION_JSON).content(REFRESH_BODY))
    // .andExpect(status().isNoContent());
    // }

    // @Test
    // void login_isPublic() throws Exception {
    // // An empty body is invalid (400), which proves the request got past the
    // security layer.
    // mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
    // .andExpect(status().isBadRequest());
    // }

    @Test
    void me_withoutToken_returns401() throws Exception {
        mvc.perform(get("/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void me_withToken_returns200() throws Exception {
        mvc.perform(get("/auth/me").with(user(10L, Role.USER))).andExpect(status().isOk());
    }
}

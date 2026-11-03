package ci.architectjuniors.kobapay.userwallet.auth.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import ci.architectjuniors.kobapay.common.security.JwtProperties;
import ci.architectjuniors.kobapay.common.security.Role;
import ci.architectjuniors.kobapay.common.security.SecurityErrorHandler;
import ci.architectjuniors.kobapay.userwallet.service.auth.JwtService;
import ci.architectjuniors.kobapay.userwallet.configuration.SecurityConfig;
import ci.architectjuniors.kobapay.userwallet.controller.AuthController;
import ci.architectjuniors.kobapay.userwallet.service.auth.AuthService;
import ci.architectjuniors.kobapay.userwallet.service.user.UserService;

/** Only register and login are public; refresh, logout and /me require a valid access token. */
@WebMvcTest(AuthController.class)
@EnableConfigurationProperties(JwtProperties.class)
@Import({ SecurityConfig.class, JwtService.class, SecurityErrorHandler.class })
@TestPropertySource(properties = {
        "app.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.jwt.expiration=30m",
        "app.jwt.issuer=koba-pay-test" })
class AuthControllerSecurityTest {

    private static final String REFRESH_BODY = "{\"refreshToken\": \"some-refresh-token\"}";

    @Autowired
    MockMvc mvc;
    @Autowired
    JwtService jwt;
    @MockitoBean
    AuthService authService;
    @MockitoBean
    UserService userService;

    @Test
    void refresh_withoutToken_returns401() throws Exception {
        mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON).content(REFRESH_BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logout_withoutToken_returns401() throws Exception {
        mvc.perform(post("/api/v1/auth/logout").contentType(MediaType.APPLICATION_JSON).content(REFRESH_BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logout_withValidToken_returns204() throws Exception {
        mvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + jwt.generate(10L, Role.USER))
                .contentType(MediaType.APPLICATION_JSON).content(REFRESH_BODY))
                .andExpect(status().isNoContent());
    }

    @Test
    void login_isPublic() throws Exception {
        // An empty body is invalid (400), which proves the request got past the security layer.
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }
}

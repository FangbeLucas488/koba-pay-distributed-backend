package ci.architectjuniors.kobapay.userwallet.wallet.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import ci.architectjuniors.kobapay.userwallet.configuration.JwtProperties;
import ci.architectjuniors.kobapay.userwallet.configuration.JwtService;
import ci.architectjuniors.kobapay.userwallet.configuration.SecurityConfig;
import ci.architectjuniors.kobapay.userwallet.configuration.SecurityErrorHandler;
import ci.architectjuniors.kobapay.userwallet.configuration.WalletSecurity;
import ci.architectjuniors.kobapay.userwallet.controller.WalletController;
import ci.architectjuniors.kobapay.userwallet.model.entity.Role;
import ci.architectjuniors.kobapay.userwallet.repository.WalletRepository;
import ci.architectjuniors.kobapay.userwallet.service.WalletService;

/** Verifies authentication and ownership rules for wallet endpoints. */
@WebMvcTest(WalletController.class)
@EnableConfigurationProperties(JwtProperties.class)
@Import({ SecurityConfig.class, JwtService.class, SecurityErrorHandler.class, WalletSecurity.class })
@TestPropertySource(properties = {
        "app.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.jwt.expiration=30m",
        "app.jwt.issuer=koba-pay-test" })
class WalletControllerSecurityTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    JwtService jwt;
    @MockitoBean
    WalletService walletService;
    @MockitoBean
    WalletRepository walletRepository;

    private String bearer(Long userId, Role role) {
        return "Bearer " + jwt.generate(userId, role);
    }

    @Test
    void noToken_returns401() throws Exception {
        mvc.perform(get("/api/v1/wallets/1")).andExpect(status().isUnauthorized());
    }

    @Test
    void invalidToken_returns401() throws Exception {
        mvc.perform(get("/api/v1/wallets/1").header("Authorization", "Bearer abc.def.ghi"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void owner_canReadOwnWallet() throws Exception {
        when(walletRepository.existsByIdAndUserId(1L, 10L)).thenReturn(true);

        mvc.perform(get("/api/v1/wallets/1").header("Authorization", bearer(10L, Role.USER)))
                .andExpect(status().isOk());
    }

    @Test
    void nonOwner_cannotReadAnotherWallet_returns403() throws Exception {
        when(walletRepository.existsByIdAndUserId(1L, 99L)).thenReturn(false);

        mvc.perform(get("/api/v1/wallets/1").header("Authorization", bearer(99L, Role.USER)))
                .andExpect(status().isForbidden());
    }

    @Test
    void user_cannotListAllWallets_returns403() throws Exception {
        mvc.perform(get("/api/v1/wallets").header("Authorization", bearer(10L, Role.USER)))
                .andExpect(status().isForbidden());
    }

    @Test
    void admin_canListAllWallets() throws Exception {
        mvc.perform(get("/api/v1/wallets").header("Authorization", bearer(1L, Role.ADMIN)))
                .andExpect(status().isOk());
    }

    @Test
    void user_cannotReadWalletByAnotherUserId_returns403() throws Exception {
        mvc.perform(get("/api/v1/wallets/by-user/11").header("Authorization", bearer(10L, Role.USER)))
                .andExpect(status().isForbidden());
    }
}
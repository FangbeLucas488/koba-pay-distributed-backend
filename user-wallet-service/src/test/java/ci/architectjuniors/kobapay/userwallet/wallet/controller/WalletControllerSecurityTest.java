package ci.architectjuniors.kobapay.userwallet.wallet.controller;

import ci.architectjuniors.kobapay.common.security.KeycloakJwtAuthenticationConverter;
import ci.architectjuniors.kobapay.common.security.Role;
import ci.architectjuniors.kobapay.common.security.SecurityErrorHandler;
import ci.architectjuniors.kobapay.userwallet.configuration.SecurityConfig;
import ci.architectjuniors.kobapay.userwallet.configuration.security.WalletSecurity;
import ci.architectjuniors.kobapay.userwallet.controller.WalletController;
import ci.architectjuniors.kobapay.userwallet.repository.WalletRepository;
import ci.architectjuniors.kobapay.userwallet.service.wallet.WalletService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static ci.architectjuniors.kobapay.userwallet.support.TestTokens.service;
import static ci.architectjuniors.kobapay.userwallet.support.TestTokens.user;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Who may read a wallet (role / ownership) and who may move a balance (service scope only).
 * Signature, issuer and audience are checked by Spring's JwtDecoder (mocked here).
 */
@WebMvcTest(WalletController.class)
@Import({SecurityConfig.class, KeycloakJwtAuthenticationConverter.class, SecurityErrorHandler.class,
        WalletSecurity.class})
class WalletControllerSecurityTest {

    private static final String MOVEMENT = "{\"amount\": 1000, \"reference\": \"" + UUID.randomUUID() + "\"}";

    @Autowired
    MockMvc mvc;
    @MockitoBean
    WalletService walletService;
    @MockitoBean
    WalletRepository walletRepository;
    @MockitoBean
    JwtDecoder jwtDecoder;

    @Test
    void noToken_returns401() throws Exception {
        mvc.perform(get("/api/v1/wallets/1")).andExpect(status().isUnauthorized());
    }

    @Test
    void owner_canReadOwnWallet() throws Exception {
        when(walletRepository.existsByIdAndUserId(1L, 10L)).thenReturn(true);

        mvc.perform(get("/api/v1/wallets/1").with(user(10L, Role.USER))).andExpect(status().isOk());
    }

    @Test
    void nonOwner_cannotReadAnotherWallet_returns403() throws Exception {
        when(walletRepository.existsByIdAndUserId(1L, 99L)).thenReturn(false);

        mvc.perform(get("/api/v1/wallets/1").with(user(99L, Role.USER))).andExpect(status().isForbidden());
    }

    @Test
    void user_cannotListAllWallets_returns403() throws Exception {
        mvc.perform(get("/api/v1/wallets").with(user(10L, Role.USER))).andExpect(status().isForbidden());
    }

    @Test
    void admin_canListAllWallets() throws Exception {
        mvc.perform(get("/api/v1/wallets").with(user(1L, Role.ADMIN))).andExpect(status().isOk());
    }

    // ---------- credit / debit: service scopes only ----------

    @Test
    void creditScope_canCredit() throws Exception {
        mvc.perform(post("/api/v1/wallets/1/credit").contentType(MediaType.APPLICATION_JSON).content(MOVEMENT)
                .with(service("wallet:credit"))).andExpect(status().isOk());
    }

    @Test
    void debitScope_canDebit() throws Exception {
        mvc.perform(post("/api/v1/wallets/1/debit").contentType(MediaType.APPLICATION_JSON).content(MOVEMENT)
                .with(service("wallet:debit"))).andExpect(status().isOk());
    }

    @Test
    void creditScope_cannotDebit_returns403() throws Exception {
        mvc.perform(post("/api/v1/wallets/1/debit").contentType(MediaType.APPLICATION_JSON).content(MOVEMENT)
                .with(service("wallet:credit"))).andExpect(status().isForbidden());
    }

    @Test
    void user_evenAdminWithUserScopes_cannotCreditDirectly_returns403() throws Exception {
        mvc.perform(post("/api/v1/wallets/1/credit").contentType(MediaType.APPLICATION_JSON).content(MOVEMENT)
                        .with(user(1L, Role.ADMIN, "wallet:deposit", "wallet:withdraw", "transfer:send")))
                .andExpect(status().isForbidden());
    }
}

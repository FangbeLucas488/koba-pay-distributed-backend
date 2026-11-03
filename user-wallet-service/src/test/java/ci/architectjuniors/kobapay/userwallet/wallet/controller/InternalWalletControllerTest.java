package ci.architectjuniors.kobapay.userwallet.wallet.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import ci.architectjuniors.kobapay.common.exception.InsufficientBalanceException;
import ci.architectjuniors.kobapay.userwallet.controller.InternalWalletController;
import ci.architectjuniors.kobapay.userwallet.exception.GlobalExceptionHandler;
import ci.architectjuniors.kobapay.userwallet.model.dto.wallet.WalletResponse;
import ci.architectjuniors.kobapay.userwallet.service.wallet.WalletService;

/**
 * Unit tests for {@link InternalWalletController}: HTTP codes and JSON only, with the service mocked.
 * Who may call these routes (service token) is covered by InternalWalletControllerSecurityTest.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InternalWalletController")
class InternalWalletControllerTest {

    private static final UUID REFERENCE = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final String MOVEMENT_JSON = "{\"amount\": 1000, \"reference\": \"" + REFERENCE + "\"}";

    // Test wallet: id 1, owner 5, balance 2500 XOF
    private static final WalletResponse WALLET = new WalletResponse(
            1L, 5L, new BigDecimal("2500"), "XOF", Instant.parse("2026-10-07T10:00:00Z"),
            "Awa", "Kouassi", "+2250701020304");

    @Mock
    private WalletService walletService;

    @InjectMocks
    private InternalWalletController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("POST /internal/v1/wallets/{id}/credit: 200 and the credited wallet")
    void credit_shouldReturnWallet() throws Exception {
        when(walletService.credit(eq(1L), any(BigDecimal.class), eq(REFERENCE))).thenReturn(WALLET);

        mockMvc.perform(post("/internal/v1/wallets/1/credit").contentType(MediaType.APPLICATION_JSON)
                .content(MOVEMENT_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(2500));
    }

    @Test
    @DisplayName("POST /internal/v1/wallets/{id}/debit: 422 when the balance is insufficient")
    void debit_shouldReturn422WhenInsufficient() throws Exception {
        when(walletService.debit(eq(1L), any(BigDecimal.class), eq(REFERENCE)))
                .thenThrow(new InsufficientBalanceException(new BigDecimal("500"), new BigDecimal("1000")));

        mockMvc.perform(post("/internal/v1/wallets/1/debit").contentType(MediaType.APPLICATION_JSON)
                .content(MOVEMENT_JSON))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("POST /internal/v1/wallets/{id}/credit: 400 when the reference is missing")
    void credit_shouldReturn400WithoutReference() throws Exception {
        mockMvc.perform(post("/internal/v1/wallets/1/credit").contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\": 1000}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(walletService);
    }
}

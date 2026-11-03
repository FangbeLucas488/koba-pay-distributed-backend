package ci.architectjuniors.kobapay.userwallet.wallet.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.MediaType;
import ci.architectjuniors.kobapay.common.exception.InsufficientBalanceException;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import ci.architectjuniors.kobapay.userwallet.controller.WalletController;
import ci.architectjuniors.kobapay.userwallet.exception.GlobalExceptionHandler;
import ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException;
import ci.architectjuniors.kobapay.common.dto.PageResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.WalletBalanceResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.WalletResponse;
import ci.architectjuniors.kobapay.userwallet.service.WalletService;

/**
 * Unit tests for {@link WalletController} (wallet endpoints).
 *
 * HTTP requests are simulated with MockMvc, WITHOUT a running server or a
 * database. The {@link WalletService} is a mock: we dictate its responses and
 * check the HTTP status code and the JSON returned. Deposit, withdrawal and
 * history now live in transaction-management-service.
 *
 * Run this class only:
 * {@code ./mvnw test -Dtest=WalletControllerTest}
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("WalletController")
class WalletControllerTest {

        // Test wallet: id 1, owner 5, balance 2500 XOF
        private static final WalletResponse WALLET = new WalletResponse(
                        1L, 5L, new BigDecimal("2500"), "XOF", Instant.parse("2026-10-07T10:00:00Z"),
                        "Awa", "Kouassi", "+2250701020304");

        @Mock
        private WalletService walletService;

        @InjectMocks
        private WalletController controller;

        private MockMvc mockMvc;

        @BeforeEach
        void setUp() {
                mockMvc = MockMvcBuilders.standaloneSetup(controller)
                                .setControllerAdvice(new GlobalExceptionHandler())
                                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                                .build();
        }

        // ==================================================================
        // GET /api/v1/wallets (list)
        // ==================================================================

        @Test
        @DisplayName("GET /wallets: 200 and a page of wallets")
        void findAll_shouldReturnPage() throws Exception {
                when(walletService.findAll(any(Pageable.class)))
                                .thenReturn(new PageResponse<>(List.of(WALLET), 0, 20, 1, 1));

                mockMvc.perform(get("/api/v1/wallets"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.content[0].id").value(1))
                                .andExpect(jsonPath("$.totalElements").value(1));
        }

        // ==================================================================
        // GET /api/v1/wallets/{id} and /by-user/{userId}
        // ==================================================================

        @Test
        @DisplayName("GET /wallets/{id}: 200 with balance, currency and owner")
        void getById_shouldReturn200() throws Exception {
                when(walletService.getById(1L)).thenReturn(WALLET);

                mockMvc.perform(get("/api/v1/wallets/1"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id").value(1))
                                .andExpect(jsonPath("$.userId").value(5))
                                .andExpect(jsonPath("$.balance").value(2500))
                                .andExpect(jsonPath("$.currency").value("XOF"));
        }

        @Test
        @DisplayName("GET /wallets/{id}: 404 if the wallet does not exist")
        void getById_shouldReturn404WhenUnknown() throws Exception {
                when(walletService.getById(99L)).thenThrow(new ResourceNotFoundException("Portefeuille", 99L));

                mockMvc.perform(get("/api/v1/wallets/99"))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.message").value("Portefeuille introuvable (id=99)"))
                                .andExpect(jsonPath("$.path").value("/api/v1/wallets/99"));
        }

        @Test
        @DisplayName("GET /wallets/{id}: 400 if the id is not a number")
        void getById_shouldReturn400WhenIdIsNotANumber() throws Exception {
                mockMvc.perform(get("/api/v1/wallets/abc"))
                                .andExpect(status().isBadRequest());

                verifyNoInteractions(walletService);
        }

        @Test
        @DisplayName("GET /wallets/by-user/{userId}: 200 and the user's wallet")
        void getByUserId_shouldReturn200() throws Exception {
                when(walletService.getByUserId(5L)).thenReturn(WALLET);

                mockMvc.perform(get("/api/v1/wallets/by-user/5"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id").value(1))
                                .andExpect(jsonPath("$.userId").value(5));
        }

        @Test
        @DisplayName("GET /wallets/by-user/{userId}: 404 if the user has no wallet")
        void getByUserId_shouldReturn404WhenNoWallet() throws Exception {
                when(walletService.getByUserId(99L)).thenThrow(new ResourceNotFoundException("Portefeuille", 99L));

                mockMvc.perform(get("/api/v1/wallets/by-user/99"))
                                .andExpect(status().isNotFound());
        }

        // ==================================================================
        // GET /api/v1/wallets/{id}/balance
        // ==================================================================

        @Test
        @DisplayName("GET /wallets/{id}/balance: 200 with the balance")
        void getBalance_shouldReturnBalance() throws Exception {
                when(walletService.getBalance(1L))
                                .thenReturn(new WalletBalanceResponse(1L, new BigDecimal("2500"), "XOF"));

                mockMvc.perform(get("/api/v1/wallets/1/balance"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.walletId").value(1))
                                .andExpect(jsonPath("$.balance").value(2500))
                                .andExpect(jsonPath("$.currency").value("XOF"));
        }

        @Test
        @DisplayName("GET /wallets/{id}/balance: 404 if the wallet does not exist")
        void getBalance_shouldReturn404WhenUnknown() throws Exception {
                when(walletService.getBalance(99L)).thenThrow(new ResourceNotFoundException("Portefeuille", 99L));

                mockMvc.perform(get("/api/v1/wallets/99/balance"))
                                .andExpect(status().isNotFound());
        }

        // ==================================================================
        // GET /by-phone, POST /{id}/credit and /{id}/debit
        // ==================================================================

        private static final UUID REFERENCE = UUID.fromString("11111111-1111-1111-1111-111111111111");
        private static final String MOVEMENT_JSON = "{\"amount\": 1000, \"reference\": \"" + REFERENCE + "\"}";

        @Test
        @DisplayName("GET /wallets/by-phone: 200 and the wallet with its owner")
        void getByPhoneNumber_shouldReturnWallet() throws Exception {
                when(walletService.getByPhoneNumber("+2250701020304")).thenReturn(WALLET);

                mockMvc.perform(get("/api/v1/wallets/by-phone").param("phoneNumber", "+2250701020304"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.ownerFirstName").value("Awa"));
        }

        @Test
        @DisplayName("POST /wallets/{id}/credit: 200 and the credited wallet")
        void credit_shouldReturnWallet() throws Exception {
                when(walletService.credit(eq(1L), any(BigDecimal.class), eq(REFERENCE))).thenReturn(WALLET);

                mockMvc.perform(post("/api/v1/wallets/1/credit").contentType(MediaType.APPLICATION_JSON)
                                .content(MOVEMENT_JSON))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.balance").value(2500));
        }

        @Test
        @DisplayName("POST /wallets/{id}/debit: 422 when the balance is insufficient")
        void debit_shouldReturn422WhenInsufficient() throws Exception {
                when(walletService.debit(eq(1L), any(BigDecimal.class), eq(REFERENCE)))
                                .thenThrow(new InsufficientBalanceException(new BigDecimal("500"), new BigDecimal("1000")));

                mockMvc.perform(post("/api/v1/wallets/1/debit").contentType(MediaType.APPLICATION_JSON)
                                .content(MOVEMENT_JSON))
                                .andExpect(status().isUnprocessableEntity());
        }

        @Test
        @DisplayName("POST /wallets/{id}/credit: 400 when the reference is missing")
        void credit_shouldReturn400WithoutReference() throws Exception {
                mockMvc.perform(post("/api/v1/wallets/1/credit").contentType(MediaType.APPLICATION_JSON)
                                .content("{\"amount\": 1000}"))
                                .andExpect(status().isBadRequest());

                verifyNoInteractions(walletService);
        }
}

package ci.architectjuniors.kobapay.userwallet.wallet.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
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

import ci.architectjuniors.kobapay.userwallet.controller.InternalWalletController;
import ci.architectjuniors.kobapay.userwallet.exception.BusinessRuleException;
import ci.architectjuniors.kobapay.userwallet.exception.GlobalExceptionHandler;
import ci.architectjuniors.kobapay.userwallet.exception.InsufficientBalanceException;
import ci.architectjuniors.kobapay.userwallet.exception.ResourceNotFoundException;
import ci.architectjuniors.kobapay.userwallet.model.dto.InternalWalletResponse;
import ci.architectjuniors.kobapay.userwallet.service.InternalWalletService;

/**
 * Tests the internal API used by transaction-management-service with standalone
 * MockMvc. Service
 * authentication and {@code @PreAuthorize} are outside this controller test;
 * HTTP status codes are
 * verified because the caller uses them to classify remote outcomes.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InternalWalletController")
class InternalWalletControllerTest {

        private static final UUID REFERENCE = UUID.fromString("3f2b8c1e-5d4a-4e9b-8a7c-1d2e3f4a5b6c");
        private static final InternalWalletResponse WALLET = new InternalWalletResponse(
                        1L, 5L, new BigDecimal("2500"), "Awa", "Kouassi", "+2250701020304");

        @Mock
        private InternalWalletService internalWalletService;

        @InjectMocks
        private InternalWalletController controller;

        private MockMvc mockMvc;

        @BeforeEach
        void setUp() {
                mockMvc = MockMvcBuilders.standaloneSetup(controller)
                                .setControllerAdvice(new GlobalExceptionHandler())
                                .build();
        }

        // ------------------------------------------------------------------ wallet
        // lookups

        @Test
        @DisplayName("GET /{id}: 200 with the balance and wallet owner's details")
        void getById_shouldReturn200() throws Exception {
                when(internalWalletService.getById(1L)).thenReturn(WALLET);

                mockMvc.perform(get("/internal/wallets/1"))
                                .andExpect(status().isOk())
                                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                                .andExpect(jsonPath("$.id").value(1))
                                .andExpect(jsonPath("$.userId").value(5))
                                .andExpect(jsonPath("$.balance").value(2500))
                                .andExpect(jsonPath("$.ownerFirstName").value("Awa"))
                                .andExpect(jsonPath("$.ownerLastName").value("Kouassi"))
                                .andExpect(jsonPath("$.ownerPhoneNumber").value("+2250701020304"));
        }

        @Test
        @DisplayName("GET /{id}: 404 with the expected error message, 400 when the ID is not numeric")
        void getById_shouldMapErrors() throws Exception {
                when(internalWalletService.getById(99L)).thenThrow(new ResourceNotFoundException("Portefeuille", 99L));

                mockMvc.perform(get("/internal/wallets/99"))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.message").value("Portefeuille introuvable (id=99)"))
                                .andExpect(jsonPath("$.path").value("/internal/wallets/99"));
                mockMvc.perform(get("/internal/wallets/abc")).andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("GET /by-user/{userId}: 200 when found or 404 when missing")
        void getByUserId_shouldMapResults() throws Exception {
                when(internalWalletService.getByUserId(5L)).thenReturn(WALLET);
                when(internalWalletService.getByUserId(6L))
                                .thenThrow(new ResourceNotFoundException("Portefeuille de l'utilisateur", 6L));

                mockMvc.perform(get("/internal/wallets/by-user/5"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.userId").value(5));
                mockMvc.perform(get("/internal/wallets/by-user/6")).andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("GET /by-phone?phoneNumber=: preserves the phone number's \"+\" and returns 404 when unknown")
        void getByPhone_shouldKeepPlusSign() throws Exception {
                when(internalWalletService.getByPhoneNumber("+2250701020304")).thenReturn(WALLET);
                when(internalWalletService.getByPhoneNumber("0500000000"))
                                .thenThrow(new ResourceNotFoundException("Portefeuille du numéro", "+2250500000000"));

                mockMvc.perform(get("/internal/wallets/by-phone").param("phoneNumber", "+2250701020304"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.ownerPhoneNumber").value("+2250701020304"));
                mockMvc.perform(get("/internal/wallets/by-phone").param("phoneNumber", "0500000000"))
                                .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("GET /by-phone without a parameter: 400 and no service call")
        void getByPhone_shouldReturn400WithoutParam() throws Exception {
                mockMvc.perform(get("/internal/wallets/by-phone")).andExpect(status().isBadRequest());

                verifyNoInteractions(internalWalletService);
        }

        // ------------------------------------------------------------------ credit /
        // debit

        @Test
        @DisplayName("POST /{id}/credit: 200, forwards the amount and reference, and returns the new balance")
        void credit_shouldReturn200() throws Exception {
                when(internalWalletService.credit(eq(1L), any(), eq(REFERENCE)))
                                .thenReturn(new InternalWalletResponse(1L, 5L, new BigDecimal("7500"), "Awa", "Kouassi",
                                                "+2250701020304"));

                mockMvc.perform(post("/internal/wallets/1/credit").contentType(MediaType.APPLICATION_JSON)
                                .content("{\"amount\":5000,\"reference\":\"" + REFERENCE + "\"}"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.balance").value(7500));

                org.mockito.ArgumentCaptor<BigDecimal> amount = org.mockito.ArgumentCaptor.forClass(BigDecimal.class);
                verify(internalWalletService).credit(eq(1L), amount.capture(), eq(REFERENCE));
                assertThat(amount.getValue()).isEqualByComparingTo("5000");
        }

        @Test
        @DisplayName("POST /{id}/debit: 200 and delegates to debit without calling credit")
        void debit_shouldReturn200() throws Exception {
                when(internalWalletService.debit(eq(1L), any(), eq(REFERENCE)))
                                .thenReturn(new InternalWalletResponse(1L, 5L, new BigDecimal("500"), "Awa", "Kouassi",
                                                "+2250701020304"));

                mockMvc.perform(post("/internal/wallets/1/debit").contentType(MediaType.APPLICATION_JSON)
                                .content("{\"amount\":2000,\"reference\":\"" + REFERENCE + "\"}"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.balance").value(500));

                verify(internalWalletService).debit(eq(1L), any(), eq(REFERENCE));
                org.mockito.Mockito.verifyNoMoreInteractions(internalWalletService);
        }

        @Test
        @DisplayName("POST /{id}/debit: 422 for insufficient balance, a definitive refusal rather than an outage")
        void debit_shouldReturn422WhenInsufficient() throws Exception {
                when(internalWalletService.debit(eq(1L), any(), eq(REFERENCE)))
                                .thenThrow(new InsufficientBalanceException(new BigDecimal("100"),
                                                new BigDecimal("5000")));

                mockMvc.perform(post("/internal/wallets/1/debit").contentType(MediaType.APPLICATION_JSON)
                                .content("{\"amount\":5000,\"reference\":\"" + REFERENCE + "\"}"))
                                .andExpect(status().isUnprocessableEntity())
                                .andExpect(jsonPath("$.message").value(
                                                "Solde insuffisant : solde actuel 100 XOF, montant demandé 5000 XOF"));
        }

        @Test
        @DisplayName("POST /{id}/credit: 409 when the reference was used for a different operation")
        void credit_shouldReturn409WhenReferenceReused() throws Exception {
                when(internalWalletService.credit(eq(1L), any(), eq(REFERENCE)))
                                .thenThrow(new BusinessRuleException(
                                                "La référence a déjà été utilisée pour une autre opération"));

                mockMvc.perform(post("/internal/wallets/1/credit").contentType(MediaType.APPLICATION_JSON)
                                .content("{\"amount\":5000,\"reference\":\"" + REFERENCE + "\"}"))
                                .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("POST /{id}/credit: 404 when the wallet is unknown")
        void credit_shouldReturn404WhenWalletUnknown() throws Exception {
                when(internalWalletService.credit(eq(9L), any(), any()))
                                .thenThrow(new ResourceNotFoundException("Portefeuille", 9L));

                mockMvc.perform(post("/internal/wallets/9/credit").contentType(MediaType.APPLICATION_JSON)
                                .content("{\"amount\":5000,\"reference\":\"" + REFERENCE + "\"}"))
                                .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("POST credit/debit: 400 with fieldErrors for a missing, zero, or decimal amount, or a missing reference")
        void creditAndDebit_shouldValidateBody() throws Exception {
                mockMvc.perform(post("/internal/wallets/1/credit").contentType(MediaType.APPLICATION_JSON)
                                .content("{}"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.fieldErrors.amount").exists())
                                .andExpect(jsonPath("$.fieldErrors.reference").exists());
                mockMvc.perform(post("/internal/wallets/1/debit").contentType(MediaType.APPLICATION_JSON)
                                .content("{\"amount\":0,\"reference\":\"" + REFERENCE + "\"}"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.fieldErrors.amount").exists());
                mockMvc.perform(post("/internal/wallets/1/debit").contentType(MediaType.APPLICATION_JSON)
                                .content("{\"amount\":10.5,\"reference\":\"" + REFERENCE + "\"}"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.fieldErrors.amount").exists());

                verifyNoInteractions(internalWalletService);
        }

        @Test
        @DisplayName("POST credit: 400 for an invalid UUID or malformed JSON, 415 for a non-JSON content type")
        void credit_shouldRejectBadBodies() throws Exception {
                mockMvc.perform(post("/internal/wallets/1/credit").contentType(MediaType.APPLICATION_JSON)
                                .content("{\"amount\":5000,\"reference\":\"pas-un-uuid\"}"))
                                .andExpect(status().isBadRequest());
                mockMvc.perform(post("/internal/wallets/1/credit").contentType(MediaType.APPLICATION_JSON)
                                .content("{oups"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.message").value("Corps de la requête illisible ou mal formé"));
                mockMvc.perform(post("/internal/wallets/1/credit").contentType(MediaType.TEXT_PLAIN).content("x"))
                                .andExpect(status().isUnsupportedMediaType());

                verifyNoInteractions(internalWalletService);
        }
}

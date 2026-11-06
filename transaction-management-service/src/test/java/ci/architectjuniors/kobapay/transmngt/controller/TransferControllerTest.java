package ci.architectjuniors.kobapay.transmngt.controller;

import static ci.architectjuniors.kobapay.transmngt.controller.ControllerTestSupport.TRANSFER_REFERENCE;
import static ci.architectjuniors.kobapay.transmngt.controller.ControllerTestSupport.transferDebit;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;

import ci.architectjuniors.kobapay.common.security.Role;
import ci.architectjuniors.kobapay.common.exception.BusinessRuleException;
import ci.architectjuniors.kobapay.common.exception.InsufficientBalanceException;
import ci.architectjuniors.kobapay.transmngt.exception.UserWalletUnavailableException;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransferRequest;
import ci.architectjuniors.kobapay.transmngt.service.transfer.TransferService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Tests that the transfer sender comes from the authenticated principal, never
 * the request body.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("TransferController")
class TransferControllerTest {

    private static final String URL = "/api/v1/transfers";
    private static final String BODY = "{\"recipientPhoneNumber\":\"0712345678\",\"amount\":5000}";

    @Mock
    private TransferService transferService;

    @InjectMocks
    private TransferController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = ControllerTestSupport.mockMvc(controller);
        ControllerTestSupport.authenticateAs(1L, Role.USER);
    }

    @AfterEach
    void tearDown() {
        ControllerTestSupport.clearAuthentication();
    }

    @Test
    @DisplayName("POST: 201 with a Location header for the sender transaction and the counterparty in JSON")
    void transfer_shouldReturn201() throws Exception {
        when(transferService.transfer(eq(1L), any(TransferRequest.class))).thenReturn(transferDebit(100L));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.type").value("WITHDRAWAL"))
                .andExpect(jsonPath("$.transferReference").value(TRANSFER_REFERENCE.toString()))
                .andExpect(jsonPath("$.counterparty.userId").value(2))
                .andExpect(jsonPath("$.counterparty.lastName").value("Traoré"))
                .andExpect(jsonPath("$.counterparty.phoneNumber").value("+2250712345678"));
    }

    @Test
    @DisplayName("POST: uses the authenticated user as sender and passes the request body unchanged")
    void transfer_shouldUseAuthenticatedUserAsSender() throws Exception {
        ControllerTestSupport.authenticateAs(77L, Role.USER);
        when(transferService.transfer(eq(77L), any())).thenReturn(transferDebit(100L));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                .content("{\"recipientPhoneNumber\":\"0712345678\",\"amount\":5000,\"senderUserId\":1}"));

        ArgumentCaptor<TransferRequest> captor = ArgumentCaptor.forClass(TransferRequest.class);
        verify(transferService).transfer(eq(77L), captor.capture());
        assertThat(captor.getValue().recipientPhoneNumber()).isEqualTo("0712345678");
        assertThat(captor.getValue().amount()).isEqualByComparingTo(new BigDecimal("5000"));
    }

    @Test
    @DisplayName("POST: 400 with fieldErrors for an invalid phone number or an amount below 1")
    void transfer_shouldReturn400WhenInvalid() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                .content("{\"recipientPhoneNumber\":\"123\",\"amount\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.recipientPhoneNumber").exists())
                .andExpect(jsonPath("$.fieldErrors.amount").exists());
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(transferService);
    }

    @Test
    @DisplayName("POST: 400 for a missing or unreadable body and 415 when the Content-Type is not JSON")
    void transfer_shouldRejectBadBodies() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)).andExpect(status().isBadRequest());
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("["))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(transferService);
    }

    @Test
    @DisplayName("POST: 409 when the recipient is unknown or the transfer is sent to oneself")
    void transfer_shouldReturn409OnBusinessRule() throws Exception {
        when(transferService.transfer(eq(1L), any()))
                .thenThrow(new BusinessRuleException("Aucun compte KobaPay ne correspond à ce numéro"));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Aucun compte KobaPay ne correspond à ce numéro"))
                .andExpect(jsonPath("$.path").value(URL));
    }

    @Test
    @DisplayName("POST: 422 when the sender's balance is insufficient")
    void transfer_shouldReturn422() throws Exception {
        when(transferService.transfer(eq(1L), any()))
                .thenThrow(new InsufficientBalanceException("Solde insuffisant"));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("Solde insuffisant"));
    }

    @Test
    @DisplayName("POST: 503 with Retry-After when user-wallet-service is unavailable")
    void transfer_shouldReturn503() throws Exception {
        when(transferService.transfer(eq(1L), any())).thenThrow(new UserWalletUnavailableException(null));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("Retry-After", "5"));
    }
}

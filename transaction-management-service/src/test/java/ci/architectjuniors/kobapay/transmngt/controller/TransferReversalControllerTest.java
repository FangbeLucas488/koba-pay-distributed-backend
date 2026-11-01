package ci.architectjuniors.kobapay.transmngt.controller;

import static ci.architectjuniors.kobapay.transmngt.controller.ControllerTestSupport.TRANSFER_REFERENCE;
import static ci.architectjuniors.kobapay.transmngt.controller.ControllerTestSupport.deposit;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ci.architectjuniors.kobapay.transmngt.exception.BusinessRuleException;
import ci.architectjuniors.kobapay.transmngt.exception.InsufficientBalanceException;
import ci.architectjuniors.kobapay.transmngt.exception.ResourceNotFoundException;
import ci.architectjuniors.kobapay.transmngt.exception.UserWalletUnavailableException;
import ci.architectjuniors.kobapay.transmngt.service.TransferReversalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;

/** Tests the admin-only transfer reversal endpoint; {@code @PreAuthorize} is not evaluated here. */
@ExtendWith(MockitoExtension.class)
@DisplayName("TransferReversalController")
class TransferReversalControllerTest {

    private static final String URL = "/api/v1/transfers/" + TRANSFER_REFERENCE + "/reversal";

    @Mock
    private TransferReversalService reversalService;

    @InjectMocks
    private TransferReversalController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = ControllerTestSupport.mockMvc(controller);
    }

    @Test
    @DisplayName("POST /{ref}/reversal: 201 with a Location header for the refund and a JSON body")
    void reverse_shouldReturn201() throws Exception {
        when(reversalService.reverse(TRANSFER_REFERENCE)).thenReturn(deposit(200L));

        mockMvc.perform(post(URL))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/transactions/200"))
                .andExpect(jsonPath("$.id").value(200))
                .andExpect(jsonPath("$.type").value("DEPOSIT"));

        verify(reversalService).reverse(TRANSFER_REFERENCE);
    }

    @Test
    @DisplayName("POST /{ref}/reversal: 400 when the reference is not a UUID")
    void reverse_shouldReturn400WhenReferenceInvalid() throws Exception {
        mockMvc.perform(post("/api/v1/transfers/pas-un-uuid/reversal"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Paramètre 'transferReference' invalide"));

        verifyNoInteractions(reversalService);
    }

    @Test
    @DisplayName("POST /{ref}/reversal: 404 when the transfer is unknown")
    void reverse_shouldReturn404() throws Exception {
        when(reversalService.reverse(TRANSFER_REFERENCE))
                .thenThrow(new ResourceNotFoundException("Transfert", TRANSFER_REFERENCE));

        mockMvc.perform(post(URL))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.path").value(URL));
    }

    @Test
    @DisplayName("POST /{ref}/reversal: 409 when already reversed or not the sender's latest transaction")
    void reverse_shouldReturn409() throws Exception {
        when(reversalService.reverse(TRANSFER_REFERENCE))
                .thenThrow(new BusinessRuleException("Ce transfert a déjà été annulé ou une annulation est en cours"));

        mockMvc.perform(post(URL))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Ce transfert a déjà été annulé ou une annulation est en cours"));
    }

    @Test
    @DisplayName("POST /{ref}/reversal: 422 when the recipient no longer has the funds")
    void reverse_shouldReturn422() throws Exception {
        when(reversalService.reverse(TRANSFER_REFERENCE)).thenThrow(new InsufficientBalanceException("Solde insuffisant"));

        mockMvc.perform(post(URL)).andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("POST /{ref}/reversal: 503 with Retry-After when user-wallet-service is unavailable")
    void reverse_shouldReturn503() throws Exception {
        when(reversalService.reverse(TRANSFER_REFERENCE)).thenThrow(new UserWalletUnavailableException(null));

        mockMvc.perform(post(URL))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("Retry-After", "5"));
    }

    @Test
    @DisplayName("GET on the reversal URL: 405 because only POST is exposed")
    void reverse_shouldRejectOtherMethods() throws Exception {
        mockMvc.perform(get(URL)).andExpect(status().isMethodNotAllowed());
    }
}

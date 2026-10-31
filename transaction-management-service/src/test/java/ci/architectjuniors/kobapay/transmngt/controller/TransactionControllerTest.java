package ci.architectjuniors.kobapay.transmngt.controller;

import static ci.architectjuniors.kobapay.transmngt.controller.ControllerTestSupport.REFERENCE;
import static ci.architectjuniors.kobapay.transmngt.controller.ControllerTestSupport.deposit;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import ci.architectjuniors.kobapay.transmngt.configuration.Role;
import ci.architectjuniors.kobapay.transmngt.exception.BusinessRuleException;
import ci.architectjuniors.kobapay.transmngt.exception.InsufficientBalanceException;
import ci.architectjuniors.kobapay.transmngt.exception.ResourceNotFoundException;
import ci.architectjuniors.kobapay.transmngt.exception.UserWalletUnavailableException;
import ci.architectjuniors.kobapay.transmngt.model.dto.PageResponse;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionCreateRequest;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionResponse;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionUpdateRequest;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;
import ci.architectjuniors.kobapay.transmngt.service.TransactionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Tests de {@link TransactionController} : statuts HTTP, en-têtes (Location, Retry-After),
 * type de contenu, forme du JSON et conversion des paramètres. Le service est un mock : aucune
 * logique métier n'est testée ici.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("TransactionController")
class TransactionControllerTest {

    private static final String BASE = "/api/v1/transactions";

    @Mock
    private TransactionService transactionService;

    @InjectMocks
    private TransactionController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = ControllerTestSupport.mockMvc(controller);
    }

    @AfterEach
    void tearDown() {
        ControllerTestSupport.clearAuthentication();
    }

    // ------------------------------------------------------------------ POST /transactions

    @Test
    @DisplayName("POST: 201, en-tête Location vers la ressource créée et corps JSON")
    void create_shouldReturn201WithLocation() throws Exception {
        when(transactionService.create(any(TransactionCreateRequest.class))).thenReturn(deposit(100L));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"walletId":1,"type":"DEPOSIT","amount":5000,"description":"Dépôt Orange Money"}"""))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/transactions/100"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.reference").value(REFERENCE.toString()))
                .andExpect(jsonPath("$.type").value("DEPOSIT"))
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.amount").value(5000))
                .andExpect(jsonPath("$.balanceAfter").value(15000))
                .andExpect(jsonPath("$.ownerName").value("Kouassi Awa"));
    }

    @Test
    @DisplayName("POST: le corps JSON est bien converti en TransactionCreateRequest")
    void create_shouldBindRequestBody() throws Exception {
        when(transactionService.create(any())).thenReturn(deposit(100L));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                .content("{\"walletId\":7,\"type\":\"WITHDRAWAL\",\"amount\":1200}"));

        ArgumentCaptor<TransactionCreateRequest> captor = ArgumentCaptor.forClass(TransactionCreateRequest.class);
        verify(transactionService).create(captor.capture());
        assertThat(captor.getValue().walletId()).isEqualTo(7L);
        assertThat(captor.getValue().type()).isEqualTo(TransactionType.WITHDRAWAL);
        assertThat(captor.getValue().amount()).isEqualByComparingTo("1200");
        assertThat(captor.getValue().description()).isNull();
    }

    @Test
    @DisplayName("POST: 400 avec fieldErrors si le montant est nul, décimal ou le type absent")
    void create_shouldReturn400WhenInvalid() throws Exception {
        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"walletId\":1,\"amount\":0.5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Données de la requête invalides"))
                .andExpect(jsonPath("$.fieldErrors.type").exists())
                .andExpect(jsonPath("$.fieldErrors.amount").exists())
                .andExpect(jsonPath("$.path").value(BASE));

        verifyNoInteractions(transactionService);
    }

    @Test
    @DisplayName("POST: 400 si le JSON est mal formé ou si le type est inconnu")
    void create_shouldReturn400WhenBodyUnreadable() throws Exception {
        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("{pas du json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Corps de la requête illisible ou mal formé"));
        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"walletId\":1,\"type\":\"VIREMENT\",\"amount\":10}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(transactionService);
    }

    @Test
    @DisplayName("POST: 415 si le Content-Type n'est pas JSON")
    void create_shouldReturn415WhenNotJson() throws Exception {
        mockMvc.perform(post(BASE).contentType(MediaType.TEXT_PLAIN).content("x"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    @DisplayName("POST: 404 si le portefeuille n'existe pas")
    void create_shouldReturn404WhenWalletUnknown() throws Exception {
        when(transactionService.create(any())).thenThrow(new ResourceNotFoundException("Portefeuille", 9L));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"walletId\":9,\"type\":\"DEPOSIT\",\"amount\":100}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Portefeuille introuvable (id=9)"));
    }

    @Test
    @DisplayName("POST: 422 si le solde est insuffisant")
    void create_shouldReturn422WhenInsufficientBalance() throws Exception {
        when(transactionService.create(any())).thenThrow(
                new InsufficientBalanceException(new BigDecimal("100"), new BigDecimal("5000")));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"walletId\":1,\"type\":\"WITHDRAWAL\",\"amount\":5000}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(
                        "Solde insuffisant : solde actuel 100 XOF, montant demandé 5000 XOF"));
    }

    @Test
    @DisplayName("POST: 503 avec en-tête Retry-After si user-wallet-service est indisponible")
    void create_shouldReturn503WithRetryAfter() throws Exception {
        when(transactionService.create(any())).thenThrow(new UserWalletUnavailableException(new RuntimeException()));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"walletId\":1,\"type\":\"DEPOSIT\",\"amount\":100}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("Retry-After", "5"))
                .andExpect(jsonPath("$.status").value(503));
    }

    // ------------------------------------------------------------------ GET /transactions

    @Test
    @DisplayName("GET /transactions: 200, page JSON et paramètres search/type/pagination transmis au service")
    void findAll_shouldPassFiltersAndPageable() throws Exception {
        when(transactionService.findAll(any(), any(), any(Pageable.class)))
                .thenReturn(new PageResponse<>(List.of(deposit(100L)), 1, 5, 11, 3));

        mockMvc.perform(get(BASE).param("search", "awa").param("type", "DEPOSIT")
                        .param("page", "1").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(100))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements").value(11))
                .andExpect(jsonPath("$.totalPages").value(3));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(transactionService).findAll(eq("awa"), eq(TransactionType.DEPOSIT), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(5);
    }

    @Test
    @DisplayName("GET /transactions: pagination par défaut (20 éléments, tri par date décroissante) et filtres absents")
    void findAll_shouldUseDefaults() throws Exception {
        when(transactionService.findAll(any(), any(), any())).thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get(BASE)).andExpect(status().isOk()).andExpect(jsonPath("$.content").isEmpty());

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(transactionService).findAll(eq(null), eq(null), pageable.capture());
        assertThat(pageable.getValue().getPageSize()).isEqualTo(20);
        assertThat(pageable.getValue().getSort().getOrderFor("createdAt")).isNotNull();
        assertThat(pageable.getValue().getSort().getOrderFor("createdAt").isDescending()).isTrue();
    }

    @Test
    @DisplayName("GET /transactions: 400 si le type de filtre est inconnu")
    void findAll_shouldReturn400WhenTypeInvalid() throws Exception {
        mockMvc.perform(get(BASE).param("type", "VIREMENT"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Paramètre 'type' invalide"));
    }

    // ------------------------------------------------------------------ GET /me et /wallet/{id}

    @Test
    @DisplayName("GET /me: utilise l'identifiant de l'utilisateur authentifié, jamais un paramètre de la requête")
    void findMine_shouldUseAuthenticatedUser() throws Exception {
        ControllerTestSupport.authenticateAs(42L, Role.USER);
        when(transactionService.findByUser(eq(42L), any(Pageable.class)))
                .thenReturn(new PageResponse<>(List.of(deposit(100L)), 0, 20, 1, 1));

        mockMvc.perform(get(BASE + "/me").param("userId", "999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(100));

        verify(transactionService).findByUser(eq(42L), any(Pageable.class));
    }

    @Test
    @DisplayName("GET /wallet/{walletId}: 200 et historique du portefeuille")
    void findByWallet_shouldReturnPage() throws Exception {
        when(transactionService.findByWallet(eq(1L), any(Pageable.class)))
                .thenReturn(new PageResponse<>(List.of(deposit(100L)), 0, 20, 1, 1));

        mockMvc.perform(get(BASE + "/wallet/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].walletId").value(1));
    }

    @Test
    @DisplayName("GET /wallet/{walletId}: 404 si le portefeuille est inconnu, 400 si l'id n'est pas un nombre")
    void findByWallet_shouldMapErrors() throws Exception {
        when(transactionService.findByWallet(eq(99L), any())).thenThrow(new ResourceNotFoundException("Portefeuille", 99L));

        mockMvc.perform(get(BASE + "/wallet/99")).andExpect(status().isNotFound());
        mockMvc.perform(get(BASE + "/wallet/abc")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Paramètre 'walletId' invalide"));
    }

    // ------------------------------------------------------------------ GET /{id} et /reference/{ref}

    @Test
    @DisplayName("GET /{id}: 200 avec la contrepartie à null pour un dépôt simple")
    void getById_shouldReturn200() throws Exception {
        when(transactionService.getById(100L)).thenReturn(deposit(100L));

        mockMvc.perform(get(BASE + "/100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.counterparty").doesNotExist());
    }

    @Test
    @DisplayName("GET /{id}: 404 si la transaction n'existe pas, 400 si l'id est invalide")
    void getById_shouldMapErrors() throws Exception {
        when(transactionService.getById(99L)).thenThrow(new ResourceNotFoundException("Transaction", 99L));

        mockMvc.perform(get(BASE + "/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Transaction introuvable (id=99)"))
                .andExpect(jsonPath("$.path").value(BASE + "/99"));
        mockMvc.perform(get(BASE + "/abc")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /reference/{reference}: 200, 404 si inconnue, 400 si ce n'est pas un UUID")
    void getByReference_shouldMapResults() throws Exception {
        UUID unknown = UUID.randomUUID();
        when(transactionService.getByReference(REFERENCE)).thenReturn(deposit(100L));
        when(transactionService.getByReference(unknown))
                .thenThrow(new ResourceNotFoundException("Transaction (référence)", unknown));

        mockMvc.perform(get(BASE + "/reference/" + REFERENCE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reference").value(REFERENCE.toString()));
        mockMvc.perform(get(BASE + "/reference/" + unknown)).andExpect(status().isNotFound());
        mockMvc.perform(get(BASE + "/reference/pas-un-uuid")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Paramètre 'reference' invalide"));
    }

    // ------------------------------------------------------------------ PATCH /{id}

    @Test
    @DisplayName("PATCH /{id}: 200 et la description est transmise au service")
    void updateDescription_shouldReturn200() throws Exception {
        when(transactionService.updateDescription(eq(100L), any(TransactionUpdateRequest.class)))
                .thenReturn(deposit(100L));

        mockMvc.perform(patch(BASE + "/100").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Salaire d'octobre\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(100));

        ArgumentCaptor<TransactionUpdateRequest> captor = ArgumentCaptor.forClass(TransactionUpdateRequest.class);
        verify(transactionService).updateDescription(eq(100L), captor.capture());
        assertThat(captor.getValue().description()).isEqualTo("Salaire d'octobre");
    }

    @Test
    @DisplayName("PATCH /{id}: 400 si la description dépasse 255 caractères, 404 si la transaction est inconnue")
    void updateDescription_shouldMapErrors() throws Exception {
        String tooLong = "x".repeat(256);
        mockMvc.perform(patch(BASE + "/100").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"" + tooLong + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.description").exists());
        verifyNoInteractions(transactionService);

        when(transactionService.updateDescription(eq(99L), any()))
                .thenThrow(new ResourceNotFoundException("Transaction", 99L));
        mockMvc.perform(patch(BASE + "/99").contentType(MediaType.APPLICATION_JSON).content("{\"description\":\"ok\"}"))
                .andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ DELETE /{id}

    @Test
    @DisplayName("DELETE /{id}: 204 sans corps")
    void delete_shouldReturn204() throws Exception {
        mockMvc.perform(delete(BASE + "/100"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(transactionService).delete(100L);
    }

    @Test
    @DisplayName("DELETE /{id}: 409 si la transaction est SUCCESS, 404 si elle est inconnue")
    void delete_shouldMapErrors() throws Exception {
        org.mockito.Mockito.doThrow(new BusinessRuleException("Une transaction aboutie (SUCCESS) est immuable"))
                .when(transactionService).delete(100L);
        org.mockito.Mockito.doThrow(new ResourceNotFoundException("Transaction", 99L))
                .when(transactionService).delete(99L);

        mockMvc.perform(delete(BASE + "/100")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Une transaction aboutie (SUCCESS) est immuable"));
        mockMvc.perform(delete(BASE + "/99")).andExpect(status().isNotFound());
    }
}

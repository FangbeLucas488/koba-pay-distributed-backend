package ci.architectjuniors.kobapay.transmngt.controller;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import ci.architectjuniors.kobapay.transmngt.configuration.AuthUser;
import ci.architectjuniors.kobapay.transmngt.configuration.Role;
import ci.architectjuniors.kobapay.transmngt.exception.GlobalExceptionHandler;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionCounterparty;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionResponse;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionStatus;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * Outillage commun aux tests de contrôleurs : MockMvc "standalone" (pas de serveur, pas de base,
 * pas de filtre de sécurité). Les règles {@code @PreAuthorize} ne sont donc pas évaluées ici ;
 * l'utilisateur connecté est simulé pour que {@code @AuthenticationPrincipal} soit résolu.
 */
final class ControllerTestSupport {

    static final UUID REFERENCE = UUID.fromString("3f2b8c1e-5d4a-4e9b-8a7c-1d2e3f4a5b6c");
    static final UUID TRANSFER_REFERENCE = UUID.fromString("a1b2c3d4-0000-4000-8000-00000000abcd");

    private ControllerTestSupport() {
    }

    static MockMvc mockMvc(Object controller) {
        return MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver(),
                        new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    static void authenticateAs(Long userId, Role role) {
        AuthUser principal = new AuthUser(userId, role);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, java.util.List.of()));
    }

    static void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    /** Dépôt simple de 5000 XOF sur le portefeuille 1, solde final 15000. */
    static TransactionResponse deposit(Long id) {
        return new TransactionResponse(id, REFERENCE, 1L, TransactionType.DEPOSIT, TransactionStatus.SUCCESS,
                new BigDecimal("5000"), new BigDecimal("15000"), "Dépôt Orange Money", null,
                null, null, null, null, "Kouassi Awa");
    }

    /** Côté expéditeur d'un transfert de 5000 XOF vers Moussa Traoré. */
    static TransactionResponse transferDebit(Long id) {
        return new TransactionResponse(id, REFERENCE, 1L, TransactionType.WITHDRAWAL, TransactionStatus.SUCCESS,
                new BigDecimal("5000"), new BigDecimal("10000"), null, null, TRANSFER_REFERENCE,
                new TransactionCounterparty(2L, "Traoré", "Moussa", "+2250712345678"), null, null,
                "Kouassi Awa");
    }
}

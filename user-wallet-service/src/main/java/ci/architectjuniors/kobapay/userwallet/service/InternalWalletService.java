package ci.architectjuniors.kobapay.userwallet.service;

import java.math.BigDecimal;
import java.util.UUID;

import ci.architectjuniors.kobapay.userwallet.model.dto.InternalWalletResponse;

/**
 * Opérations réservées aux autres microservices (appelées via {@code /internal/**}).
 * transaction-management-service y lit les portefeuilles et y modifie les soldes.
 */
public interface InternalWalletService {

    /** @throws ci.architectjuniors.kobapay.userwallet.exception.ResourceNotFoundException portefeuille inconnu */
    InternalWalletResponse getById(Long id);

    /** @throws ci.architectjuniors.kobapay.userwallet.exception.ResourceNotFoundException aucun portefeuille pour cet utilisateur */
    InternalWalletResponse getByUserId(Long userId);

    /**
     * Le numéro est accepté dans tous les formats ivoiriens (0701020304, +225..., 00225...).
     *
     * @throws ci.architectjuniors.kobapay.userwallet.exception.ResourceNotFoundException aucun portefeuille pour ce numéro
     */
    InternalWalletResponse getByPhoneNumber(String phoneNumber);

    /**
     * Crédite le portefeuille. Idempotent sur {@code reference} : un rejeu renvoie le résultat du
     * premier appel sans toucher au solde.
     *
     * @return le portefeuille ; {@code balance} est le solde juste après ce mouvement
     * @throws ci.architectjuniors.kobapay.userwallet.exception.ResourceNotFoundException portefeuille inconnu
     * @throws ci.architectjuniors.kobapay.userwallet.exception.BusinessRuleException     référence déjà utilisée pour une autre opération
     */
    InternalWalletResponse credit(Long id, BigDecimal amount, UUID reference);

    /**
     * Débite le portefeuille. Même contrat d'idempotence que {@link #credit}.
     *
     * @throws ci.architectjuniors.kobapay.userwallet.exception.InsufficientBalanceException solde insuffisant
     */
    InternalWalletResponse debit(Long id, BigDecimal amount, UUID reference);
}

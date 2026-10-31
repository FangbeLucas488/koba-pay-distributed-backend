package ci.architectjuniors.kobapay.transmngt.service;

import java.math.BigDecimal;
import java.util.UUID;

import ci.architectjuniors.kobapay.transmngt.model.dto.WalletView;

/**
 * Seul point d'accès de ce microservice à user-wallet-service.
 * Les utilisateurs et les portefeuilles n'existent pas dans notre base : tout passe par ici.
 */
public interface UserWalletClient {

    /** @throws ci.architectjuniors.kobapay.transmngt.exception.ResourceNotFoundException portefeuille inconnu (404) */
    WalletView getWallet(Long walletId);

    /** @throws ci.architectjuniors.kobapay.transmngt.exception.ResourceNotFoundException aucun portefeuille pour cet utilisateur (404) */
    WalletView getWalletByUserId(Long userId);

    /**
     * Le numéro est accepté tel que saisi (0701020304, +225..., 00225...) : user-wallet-service le normalise.
     *
     * @throws ci.architectjuniors.kobapay.transmngt.exception.BusinessRuleException aucun compte KobaPay pour ce numéro (404 distant)
     */
    WalletView getWalletByPhoneNumber(String phoneNumber);

    /**
     * Crédite le portefeuille et renvoie le nouveau solde. {@code reference} est la clé d'idempotence :
     * rejouer le même appel ne crédite pas deux fois.
     *
     * @throws ci.architectjuniors.kobapay.transmngt.exception.ResourceNotFoundException     portefeuille inconnu (404)
     * @throws ci.architectjuniors.kobapay.transmngt.exception.UserWalletUnavailableException service injoignable : résultat INCONNU
     */
    BigDecimal credit(Long walletId, BigDecimal amount, UUID reference);

    /**
     * Débite le portefeuille et renvoie le nouveau solde. Même contrat d'idempotence que {@link #credit}.
     *
     * @throws ci.architectjuniors.kobapay.transmngt.exception.InsufficientBalanceException solde insuffisant (422)
     */
    BigDecimal debit(Long walletId, BigDecimal amount, UUID reference);
}

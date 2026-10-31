package ci.architectjuniors.kobapay.transmngt.model.dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Portefeuille tel que renvoyé par user-wallet-service ({@code InternalWalletResponse}).
 * Le propriétaire est inclus pour qu'on puisse l'enregistrer dans la transaction (historique,
 * recherche par nom, contrepartie d'un transfert) sans refaire d'appel.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record WalletView(
        Long id,
        Long userId,
        BigDecimal balance,
        String ownerFirstName,
        String ownerLastName,
        String ownerPhoneNumber) {
}

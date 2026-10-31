package ci.architectjuniors.kobapay.transmngt.service;

import java.math.BigDecimal;
import java.util.UUID;

import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionResponse;
import ci.architectjuniors.kobapay.transmngt.model.dto.WalletView;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionStatus;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;

/** Données de test communes : Awa (portefeuille 1, utilisateur 10) et Moussa (portefeuille 2, utilisateur 20). */
final class ServiceTestData {

    static final BigDecimal AMOUNT = new BigDecimal("5000");

    private ServiceTestData() {
    }

    static WalletView awa() {
        return new WalletView(1L, 10L, new BigDecimal("15000"), "Awa", "Kouassi", "+2250701020304");
    }

    static WalletView moussa() {
        return new WalletView(2L, 20L, new BigDecimal("3000"), "Moussa", "Traoré", "+2250712345678");
    }

    /** Jambe sans contrepartie. */
    static TransactionEntity leg(Long id, WalletView owner, TransactionType type, TransactionStatus status) {
        TransactionEntity leg = new TransactionEntity();
        leg.setId(id);
        leg.setWalletId(owner.id());
        leg.setUserId(owner.userId());
        leg.setOwnerFirstName(owner.ownerFirstName());
        leg.setOwnerLastName(owner.ownerLastName());
        leg.setType(type);
        leg.setStatus(status);
        leg.setAmount(AMOUNT);
        return leg;
    }

    /** Jambe de transfert : {@code other} est l'autre côté, {@code transferReference} le lien entre les deux jambes. */
    static TransactionEntity transferLeg(Long id, WalletView owner, TransactionType type, TransactionStatus status,
            WalletView other, UUID transferReference) {
        TransactionEntity leg = leg(id, owner, type, status);
        leg.setCounterpartyWalletId(other.id());
        leg.setCounterpartyUserId(other.userId());
        leg.setCounterpartyFirstName(other.ownerFirstName());
        leg.setCounterpartyLastName(other.ownerLastName());
        leg.setCounterpartyPhoneNumber(other.ownerPhoneNumber());
        leg.setTransferReference(transferReference);
        return leg;
    }

    static TransactionResponse response(Long id) {
        return new TransactionResponse(id, UUID.randomUUID(), 1L, TransactionType.DEPOSIT, TransactionStatus.SUCCESS,
                AMOUNT, new BigDecimal("20000"), null, null, null, null, null, null);
    }
}

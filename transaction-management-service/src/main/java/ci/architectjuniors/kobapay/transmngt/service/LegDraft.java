package ci.architectjuniors.kobapay.transmngt.service;

import java.math.BigDecimal;
import java.util.UUID;

import ci.architectjuniors.kobapay.transmngt.model.dto.WalletView;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;

/**
 * Tout ce qu'il faut pour ouvrir UNE jambe de transaction (un mouvement sur un portefeuille).
 * Les services métier décrivent ce qu'ils veulent ici ; {@link TransactionRecorder} le transforme
 * en ligne PENDING. Un record de données pures : aucune dépendance, aucune logique d'infrastructure.
 */
record LegDraft(
        Long walletId,
        Long userId,
        String ownerFirstName,
        String ownerLastName,
        TransactionType type,
        BigDecimal amount,
        String description,
        Counterparty counterparty,
        UUID transferReference,
        UUID reversalOfTransferReference) {

    /** L'autre partie d'un transfert (copie des informations, pas de lien vers l'autre base). */
    record Counterparty(Long walletId, Long userId, String firstName, String lastName, String phoneNumber) {

        static Counterparty of(WalletView wallet) {
            return new Counterparty(wallet.id(), wallet.userId(), wallet.ownerFirstName(),
                    wallet.ownerLastName(), wallet.ownerPhoneNumber());
        }

        static Counterparty of(TransactionEntity leg) {
            if (leg.getCounterpartyUserId() == null) {
                return null;
            }
            return new Counterparty(leg.getCounterpartyWalletId(), leg.getCounterpartyUserId(),
                    leg.getCounterpartyFirstName(), leg.getCounterpartyLastName(),
                    leg.getCounterpartyPhoneNumber());
        }
    }

    /** Dépôt ou retrait simple, sans autre portefeuille concerné. */
    static LegDraft regular(WalletView wallet, TransactionType type, BigDecimal amount, String description) {
        return new LegDraft(wallet.id(), wallet.userId(), wallet.ownerFirstName(), wallet.ownerLastName(),
                type, amount, description, null, null, null);
    }

    /** Un côté d'un transfert entre deux utilisateurs ; {@code other} est le portefeuille de l'autre côté. */
    static LegDraft transferLeg(WalletView wallet, TransactionType type, BigDecimal amount, WalletView other,
            UUID transferReference) {
        return new LegDraft(wallet.id(), wallet.userId(), wallet.ownerFirstName(), wallet.ownerLastName(),
                type, amount, null, Counterparty.of(other), transferReference, null);
    }

    /**
     * Jambe d'ANNULATION d'un transfert : même portefeuille et même autre partie que la jambe
     * d'origine, mouvement inverse, rattachée à la nouvelle référence d'annulation.
     */
    static LegDraft reversing(TransactionEntity original, UUID reversalReference, UUID cancelledTransferReference,
            String description) {
        return opposite(original, description, Counterparty.of(original), reversalReference,
                cancelledTransferReference);
    }

    /**
     * Jambe de REMBOURSEMENT isolée (compensation d'une étape ratée) : mouvement inverse sur le même
     * portefeuille, sans contrepartie ni référence de transfert.
     */
    static LegDraft refunding(TransactionEntity original, UUID cancelledTransferReference, String description) {
        return opposite(original, description, null, null, cancelledTransferReference);
    }

    private static LegDraft opposite(TransactionEntity original, String description, Counterparty counterparty,
            UUID transferReference, UUID cancelledTransferReference) {
        TransactionType opposite = original.getType() == TransactionType.DEPOSIT
                ? TransactionType.WITHDRAWAL
                : TransactionType.DEPOSIT;
        return new LegDraft(original.getWalletId(), original.getUserId(), original.getOwnerFirstName(),
                original.getOwnerLastName(), opposite, original.getAmount(), description, counterparty,
                transferReference, cancelledTransferReference);
    }
}

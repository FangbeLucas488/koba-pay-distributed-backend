package ci.architectjuniors.kobapay.transmngt.service;

import java.math.BigDecimal;
import java.util.UUID;

import ci.architectjuniors.kobapay.transmngt.model.dto.WalletView;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;
import ci.architectjuniors.kobapay.transmngt.service.transaction.TransactionRecorder;

/**
 * Contains the data required to open one transaction leg (one movement on a wallet).
 * Business services describe a transaction leg here; {@link TransactionRecorder} converts it
 * into a PENDING row. This record contains only data, with no infrastructure dependencies.
 */
public record LegDraft(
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

    /** Counterparty details copied into the transfer without linking to the other database. */
    public record Counterparty(Long walletId, Long userId, String firstName, String lastName, String phoneNumber) {

        public static Counterparty of(WalletView wallet) {
            return new Counterparty(wallet.id(), wallet.userId(), wallet.ownerFirstName(),
                    wallet.ownerLastName(), wallet.ownerPhoneNumber());
        }

        public static Counterparty of(TransactionEntity leg) {
            if (leg.getCounterpartyUserId() == null) {
                return null;
            }
            return new Counterparty(leg.getCounterpartyWalletId(), leg.getCounterpartyUserId(),
                    leg.getCounterpartyFirstName(), leg.getCounterpartyLastName(),
                    leg.getCounterpartyPhoneNumber());
        }
    }

    /** Creates a standalone deposit or withdrawal leg. */
    public static LegDraft regular(WalletView wallet, TransactionType type, BigDecimal amount, String description) {
        return new LegDraft(wallet.id(), wallet.userId(), wallet.ownerFirstName(), wallet.ownerLastName(),
                type, amount, description, null, null, null);
    }

    /** Creates one side of a transfer; {@code other} is the counterparty wallet. */
    public static LegDraft transferLeg(WalletView wallet, TransactionType type, BigDecimal amount, WalletView other,
            UUID transferReference) {
        return new LegDraft(wallet.id(), wallet.userId(), wallet.ownerFirstName(), wallet.ownerLastName(),
                type, amount, null, Counterparty.of(other), transferReference, null);
    }

    /**
     * Creates a transfer-reversal leg with the original wallet and counterparty, an inverse
     * movement, and the new reversal reference.
     */
    public static LegDraft reversing(TransactionEntity original, UUID reversalReference, UUID cancelledTransferReference,
            String description) {
        return opposite(original, description, Counterparty.of(original), reversalReference,
                cancelledTransferReference);
    }

    /**
     * Creates a standalone refund leg to compensate for a failed step, without a counterparty or
     * transfer reference.
     */
    public static LegDraft refunding(TransactionEntity original, UUID cancelledTransferReference, String description) {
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

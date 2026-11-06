package ci.architectjuniors.kobapay.transmngt.service.transferReversal;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.architectjuniors.kobapay.common.exception.BusinessRuleException;
import ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionStatus;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;
import ci.architectjuniors.kobapay.transmngt.repository.TransactionRepository;
import ci.architectjuniors.kobapay.transmngt.service.LegDraft;
import ci.architectjuniors.kobapay.transmngt.service.transaction.TransactionRecorder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Performs the three database writes for a transfer reversal, each in a short transaction.
 * Calls to user-wallet-service occur between these writes in {@link TransferReversalServiceImpl}.
 *
 * <p>
 * The wallets now belong to another service, so this recorder locks the transfer rows in this
 * database instead. The lock is held only during {@link #claim}; the two PENDING reversal legs
 * then reserve the operation and prevent a second reversal.
 */
@Component
@RequiredArgsConstructor
public class TransferReversalRecorder {

    private static final String TRANSFER_RESOURCE = "Transfert";
    private static final String NOT_COMPLETED = "Ce transfert n'a pas abouti, il ne peut pas être annulé";
    private static final String ALREADY_REVERSED = "Ce transfert a déjà été annulé ou une annulation est en cours";
    private static final String REVERSAL_CANNOT_BE_REVERSED = "Une annulation de transfert ne peut pas être annulée";
    private static final String NOT_LAST_TRANSACTION = "Seule la dernière transaction de l'expéditeur peut être annulée";
    private static final String REVERSAL_DESCRIPTION = "Annulation de transfert";

    private final TransactionRepository transactionRepository;

    /**
     * The two PENDING reversal legs and the IDs of the original transfer legs.
     *
     * @param recipientDebit debit from the recipient to recover the funds
     * @param senderRefund   deposit that refunds the sender
     */
    public record ReversalClaim(Long originalDebitId, Long originalCreditId, TransactionEntity recipientDebit,
            TransactionEntity senderRefund) {
    }

    /**
     * Locks the transfer, checks the business rules, and reserves the reversal by creating both
     * PENDING legs in one transaction so concurrent requests cannot both succeed.
     */
    @Transactional
    public ReversalClaim claim(UUID transferReference) {
        List<TransactionEntity> legs = transactionRepository.findAllByTransferReferenceForUpdate(transferReference);
        if (legs.isEmpty()) {
            throw new ResourceNotFoundException(TRANSFER_RESOURCE, transferReference);
        }
        TransactionEntity debit = findLeg(legs, TransactionType.WITHDRAWAL).orElseThrow(
                () -> new BusinessRuleException(NOT_COMPLETED));
        TransactionEntity credit = findLeg(legs, TransactionType.DEPOSIT).orElseThrow(
                () -> new BusinessRuleException(NOT_COMPLETED));
        assertReversible(debit, credit, transferReference);

        UUID reversalReference = UUID.randomUUID();
        TransactionEntity recipientDebit = transactionRepository.save(TransactionRecorder.newEntity(
                LegDraft.reversing(credit, reversalReference, transferReference, REVERSAL_DESCRIPTION)));
        TransactionEntity senderRefund = transactionRepository.save(TransactionRecorder.newEntity(
                LegDraft.reversing(debit, reversalReference, transferReference, REVERSAL_DESCRIPTION)));
        return new ReversalClaim(debit.getId(), credit.getId(), recipientDebit, senderRefund);
    }

    /** Marks the original transfer as permanently reversed after both movements succeed. */
    @Transactional
    public void complete(ReversalClaim claim) {
        Instant reversedAt = Instant.now();
        for (Long originalLegId : List.of(claim.originalDebitId(), claim.originalCreditId())) {
            transactionRepository.findById(originalLegId)
                    .orElseThrow(() -> new IllegalStateException(
                            "Transaction %d disparue pendant l'annulation".formatted(originalLegId)))
                    .setReversedAt(reversedAt);
        }
    }

    /** Releases the reservation when the recipient's balance cannot cover the reversal. */
    @Transactional
    public void release(ReversalClaim claim) {
        transactionRepository.deleteAllById(List.of(claim.recipientDebit().getId(), claim.senderRefund().getId()));
    }

    /** Ensures the successful transfer has not been reversed and is the sender's latest transaction. */
    private void assertReversible(TransactionEntity debit, TransactionEntity credit, UUID transferReference) {
        if (debit.getStatus() != TransactionStatus.SUCCESS || credit.getStatus() != TransactionStatus.SUCCESS) {
            throw new BusinessRuleException(NOT_COMPLETED);
        }
        if (debit.getReversalOfTransferReference() != null) {
            throw new BusinessRuleException(REVERSAL_CANNOT_BE_REVERSED);
        }
        if (debit.getReversedAt() != null
                || transactionRepository.existsByReversalOfTransferReference(transferReference)) {
            throw new BusinessRuleException(ALREADY_REVERSED);
        }
        Long senderWalletId = debit.getWalletId();
        TransactionEntity senderLastTransaction = transactionRepository
                .findFirstByWalletIdOrderByCreatedAtDescIdDesc(senderWalletId)
                .orElseThrow(() -> new IllegalStateException(
                        "Le portefeuille %d n'a aucune transaction".formatted(senderWalletId)));
        if (!senderLastTransaction.getId().equals(debit.getId())) {
            throw new BusinessRuleException(NOT_LAST_TRANSACTION);
        }
    }

    private Optional<TransactionEntity> findLeg(List<TransactionEntity> legs, TransactionType type) {
        return legs.stream().filter(leg -> leg.getType() == type).findFirst();
    }
}

package ci.architectjuniors.kobapay.transmngt.service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.architectjuniors.kobapay.transmngt.exception.BusinessRuleException;
import ci.architectjuniors.kobapay.transmngt.exception.ResourceNotFoundException;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionStatus;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;
import ci.architectjuniors.kobapay.transmngt.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Les trois écritures en base d'une annulation de transfert, chacune dans sa transaction courte.
 * Les appels à user-wallet-service se font entre elles, dans {@link TransferReversalServiceImpl}.
 *
 * <p>
 * Ancienne approche (monolithe) : verrouiller les deux portefeuilles puis lire. Les portefeuilles
 * sont maintenant dans l'autre service ; on verrouille à la place les lignes du transfert dans NOTRE
 * base. Le verrou n'est tenu que le temps de {@link #claim} : l'annulation est ensuite "réservée" par
 * ses deux lignes PENDING, qui bloquent toute seconde annulation.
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
     * Les deux jambes de l'annulation (encore PENDING) et les identifiants des deux jambes d'origine.
     *
     * @param recipientDebit retrait chez le destinataire (reprend l'argent)
     * @param senderRefund   dépôt chez l'expéditeur (le rembourse)
     */
    public record ReversalClaim(Long originalDebitId, Long originalCreditId, TransactionEntity recipientDebit,
            TransactionEntity senderRefund) {
    }

    /**
     * Verrouille le transfert, vérifie les règles métier, puis réserve l'annulation en créant ses deux
     * jambes PENDING, le tout dans une seule transaction : deux administrateurs qui cliquent en même
     * temps ne peuvent pas réussir tous les deux.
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

    /** Les deux mouvements ont abouti : on marque le transfert d'origine comme annulé, pour toujours. */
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

    /** Le destinataire n'a plus l'argent : rien n'a bougé, on libère la réservation. */
    @Transactional
    public void release(ReversalClaim claim) {
        transactionRepository.deleteAllById(List.of(claim.recipientDebit().getId(), claim.senderRefund().getId()));
    }

    /** Règles métier : un transfert abouti, annulé une seule fois, et seulement s'il est la dernière transaction de l'expéditeur. */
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

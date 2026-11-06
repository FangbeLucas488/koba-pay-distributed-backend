package ci.architectjuniors.kobapay.transmngt.service;

import java.util.UUID;

import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.service.transaction.TransactionRecorder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Reverses a completed leg when a later transfer or reversal step fails.
 * <p>
 * Because the two wallets belong to another service, a database rollback cannot cover both;
 * compensation uses a recorded inverse movement.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LegCompensator {

    private static final String REFUND_DESCRIPTION = "Remboursement : opération interrompue";

    private final TransactionRecorder recorder;
    private final WalletMovementExecutor executor;

    /**
     * Never throws: the caller is already propagating the original error. If compensation also
     * fails, the PENDING refund is logged for manual recovery and can be retried idempotently.
     *
     * @param succeededLeg              completed leg to reverse
     * @param cancelledTransferReference reference stored on the refund leg
     */
    public void undo(TransactionEntity succeededLeg, UUID cancelledTransferReference) {
        try {
            executor.execute(recorder.open(
                    LegDraft.refunding(succeededLeg, cancelledTransferReference, REFUND_DESCRIPTION)));
            recorder.markReversed(succeededLeg.getId());
        } catch (RuntimeException failure) {
            log.error("RÉCONCILIATION MANUELLE REQUISE : impossible de défaire la transaction {} "
                    + "(portefeuille {}, {} XOF)", succeededLeg.getReference(), succeededLeg.getWalletId(),
                    succeededLeg.getAmount(), failure);
        }
    }
}

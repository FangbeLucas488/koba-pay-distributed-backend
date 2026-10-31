package ci.architectjuniors.kobapay.transmngt.service;

import java.util.UUID;

import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Défait une jambe déjà aboutie quand l'étape suivante d'un transfert ou d'une annulation échoue.
 * <p>
 * Il n'y a plus de transaction de base de données qui couvre les deux portefeuilles (ils sont dans
 * un autre service) : on ne peut donc pas "rollback". On compense par un mouvement inverse, tracé
 * comme une vraie transaction.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LegCompensator {

    private static final String REFUND_DESCRIPTION = "Remboursement : opération interrompue";

    private final TransactionRecorder recorder;
    private final WalletMovementExecutor executor;

    /**
     * Ne lève jamais d'exception : l'appelant est déjà en train de remonter l'erreur d'origine.
     * Si la compensation échoue elle aussi, on le crie dans les logs pour une reprise manuelle ; la
     * ligne de remboursement reste PENDING et peut être rejouée sans risque de double remboursement.
     *
     * @param succeededLeg             jambe aboutie à défaire
     * @param cancelledTransferReference référence enregistrée sur la ligne de remboursement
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

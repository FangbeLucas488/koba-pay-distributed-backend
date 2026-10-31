package ci.architectjuniors.kobapay.transmngt.service;

import java.math.BigDecimal;

import ci.architectjuniors.kobapay.transmngt.client.UserWalletClient;
import ci.architectjuniors.kobapay.transmngt.exception.UserWalletUnavailableException;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Applique UNE jambe PENDING sur user-wallet-service puis la finalise en base.
 * C'est le seul endroit qui traduit le résultat d'un appel distant en état de transaction :
 *
 * <ul>
 *   <li><b>succès</b> : la ligne passe en SUCCESS avec le solde obtenu ;</li>
 *   <li><b>refus définitif</b> (solde insuffisant, portefeuille inconnu...) : rien n'a bougé, la ligne
 *       est supprimée et l'exception remonte ;</li>
 *   <li><b>service injoignable</b> : résultat INCONNU, la ligne reste PENDING. L'opération a peut-être
 *       été appliquée ; la rejouer avec la même référence est sans danger (idempotence).</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WalletMovementExecutor {

    private final UserWalletClient userWalletClient;
    private final TransactionRecorder recorder;

    /** @return la jambe finalisée (SUCCESS, solde renseigné) */
    public TransactionEntity execute(TransactionEntity pendingLeg) {
        BigDecimal newBalance;
        try {
            newBalance = switch (pendingLeg.getType()) {
                case DEPOSIT -> userWalletClient.credit(pendingLeg.getWalletId(), pendingLeg.getAmount(),
                        pendingLeg.getReference());
                case WITHDRAWAL -> userWalletClient.debit(pendingLeg.getWalletId(), pendingLeg.getAmount(),
                        pendingLeg.getReference());
            };
        } catch (UserWalletUnavailableException unknownOutcome) {
            log.warn("Résultat inconnu pour la transaction {} (portefeuille {}) : elle reste PENDING",
                    pendingLeg.getReference(), pendingLeg.getWalletId());
            throw unknownOutcome;
        } catch (RuntimeException refused) {
            recorder.discard(pendingLeg.getId());
            throw refused;
        }
        return recorder.markSuccess(pendingLeg.getId(), newBalance);
    }
}

package ci.architectjuniors.kobapay.transmngt.service;

import java.math.BigDecimal;

import ci.architectjuniors.kobapay.transmngt.exception.UserWalletUnavailableException;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.service.transaction.TransactionRecorder;
import ci.architectjuniors.kobapay.transmngt.service.user.UserWalletClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Applies one PENDING leg through user-wallet-service and finalizes it in this database.
 * This is the only component that translates a remote call outcome into a transaction status:
 *
 * <ul>
 *   <li><b>success</b>: the row becomes SUCCESS with the returned balance;</li>
 *   <li><b>definitive refusal</b> (insufficient balance, unknown wallet, etc.): no balance changes,
 *       the row is deleted, and the exception is propagated;</li>
 *   <li><b>service unavailable</b>: the outcome is unknown, so the row remains PENDING. The
 *       operation may have been applied; retrying with the same reference is safe.</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WalletMovementExecutor {

    private final UserWalletClient userWalletClient;
    private final TransactionRecorder recorder;

    /** @return the finalized leg with SUCCESS status and its updated balance */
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

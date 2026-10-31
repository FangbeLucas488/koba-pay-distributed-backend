package ci.architectjuniors.kobapay.transmngt.service;

import java.util.UUID;

import ci.architectjuniors.kobapay.transmngt.exception.UserWalletUnavailableException;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionResponse;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.model.mapper.TransactionMapper;
import ci.architectjuniors.kobapay.transmngt.service.TransferReversalRecorder.ReversalClaim;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Annulation d'un transfert : réservation (claim) → reprise chez le destinataire → remboursement de
 * l'expéditeur → finalisation. Sans @Transactional (appels distants entre les écritures).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TransferReversalServiceImpl implements TransferReversalService {

    private final TransferReversalRecorder reversalRecorder;
    private final WalletMovementExecutor executor;
    private final LegCompensator compensator;
    private final TransactionMapper mapper;

    @Override
    public TransactionResponse reverse(UUID transferReference) {
        ReversalClaim claim = reversalRecorder.claim(transferReference);

        TransactionEntity recipientDebit = takeMoneyFromRecipient(claim);
        TransactionEntity senderRefund = refundSender(claim, recipientDebit);

        reversalRecorder.complete(claim);
        return mapper.toResponse(senderRefund);
    }

    /** Le destinataire a déjà dépensé l'argent (422) : rien n'a bougé, on libère la réservation. */
    private TransactionEntity takeMoneyFromRecipient(ReversalClaim claim) {
        try {
            return executor.execute(claim.recipientDebit());
        } catch (UserWalletUnavailableException unknownOutcome) {
            throw unknownOutcome; // réservation conservée, PENDING : rejouable
        } catch (RuntimeException refused) {
            reversalRecorder.release(claim);
            throw refused;
        }
    }

    private TransactionEntity refundSender(ReversalClaim claim, TransactionEntity recipientDebit) {
        try {
            return executor.execute(claim.senderRefund());
        } catch (UserWalletUnavailableException unknownOutcome) {
            log.error("Annulation {} : argent repris au destinataire, remboursement à résultat inconnu",
                    recipientDebit.getReversalOfTransferReference());
            throw unknownOutcome;
        } catch (RuntimeException refused) {
            compensator.undo(recipientDebit, recipientDebit.getTransferReference());
            throw refused;
        }
    }
}

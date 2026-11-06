package ci.architectjuniors.kobapay.transmngt.service.transferReversal;

import java.util.UUID;

import ci.architectjuniors.kobapay.transmngt.exception.UserWalletUnavailableException;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionResponse;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.model.mapper.TransactionMapper;
import ci.architectjuniors.kobapay.transmngt.service.LegCompensator;
import ci.architectjuniors.kobapay.transmngt.service.WalletMovementExecutor;
import ci.architectjuniors.kobapay.transmngt.service.transferReversal.TransferReversalRecorder.ReversalClaim;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Reverses a transfer by claiming it, debiting the recipient, refunding the sender, and finalizing.
 * No JPA transaction remains open while remote calls are made.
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

    /** Releases the claim when the recipient's balance cannot cover the reversal. */
    private TransactionEntity takeMoneyFromRecipient(ReversalClaim claim) {
        try {
            return executor.execute(claim.recipientDebit());
        } catch (UserWalletUnavailableException unknownOutcome) {
            throw unknownOutcome; // Keep the claim and PENDING legs so the operation can be retried.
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

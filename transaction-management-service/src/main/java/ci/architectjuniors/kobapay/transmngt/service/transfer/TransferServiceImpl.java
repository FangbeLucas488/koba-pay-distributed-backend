package ci.architectjuniors.kobapay.transmngt.service.transfer;

import java.util.List;
import java.util.UUID;

import ci.architectjuniors.kobapay.common.exception.BusinessRuleException;
import ci.architectjuniors.kobapay.transmngt.exception.UserWalletUnavailableException;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionResponse;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransferRequest;
import ci.architectjuniors.kobapay.transmngt.model.dto.WalletView;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;
import ci.architectjuniors.kobapay.transmngt.model.mapper.TransactionMapper;
import ci.architectjuniors.kobapay.transmngt.service.LegCompensator;
import ci.architectjuniors.kobapay.transmngt.service.LegDraft;
import ci.architectjuniors.kobapay.transmngt.service.user.UserWalletClient;
import ci.architectjuniors.kobapay.transmngt.service.WalletMovementExecutor;
import ci.architectjuniors.kobapay.transmngt.service.transaction.TransactionRecorder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * A transfer is a saga: two PENDING legs are applied remotely in debit-then-credit order, with
 * compensation if the credit is refused. No JPA transaction remains open during remote calls.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TransferServiceImpl implements TransferService {

    private static final String SELF_TRANSFER = "Vous ne pouvez pas vous envoyer de l'argent à vous-même";

    private final UserWalletClient userWalletClient;
    private final TransactionRecorder recorder;
    private final WalletMovementExecutor executor;
    private final LegCompensator compensator;
    private final TransactionMapper mapper;

    @Override
    public TransactionResponse transfer(Long senderUserId, TransferRequest request) {
        WalletView sender = userWalletClient.getWalletByUserId(senderUserId);
        WalletView recipient = userWalletClient.getWalletByPhoneNumber(request.recipientPhoneNumber());
        if (recipient.userId().equals(senderUserId)) {
            throw new BusinessRuleException(SELF_TRANSFER);
        }

        UUID transferReference = UUID.randomUUID();
        List<TransactionEntity> legs = recorder.openAll(
                LegDraft.transferLeg(sender, TransactionType.WITHDRAWAL, request.amount(), recipient, transferReference),
                LegDraft.transferLeg(recipient, TransactionType.DEPOSIT, request.amount(), sender, transferReference));
        TransactionEntity debitLeg = legs.get(0);
        TransactionEntity creditLeg = legs.get(1);

        TransactionEntity completedDebit = debit(debitLeg, creditLeg);
        credit(completedDebit, creditLeg, transferReference);
        return mapper.toResponse(completedDebit);
    }

    /** A definitive debit refusal leaves the balance unchanged, so the credit leg is discarded. */
    private TransactionEntity debit(TransactionEntity debitLeg, TransactionEntity creditLeg) {
        try {
            return executor.execute(debitLeg);
        } catch (UserWalletUnavailableException unknownOutcome) {
            throw unknownOutcome; // Both legs remain PENDING.
        } catch (RuntimeException refused) {
            recorder.discard(creditLeg.getId());
            throw refused;
        }
    }

    private void credit(TransactionEntity completedDebit, TransactionEntity creditLeg, UUID transferReference) {
        try {
            executor.execute(creditLeg);
        } catch (UserWalletUnavailableException unknownOutcome) {
            log.error("Transfert {} : débit effectué, crédit à résultat inconnu (reste PENDING)", transferReference);
            throw unknownOutcome;
        } catch (RuntimeException refused) {
            compensator.undo(completedDebit, transferReference);
            throw refused;
        }
    }
}

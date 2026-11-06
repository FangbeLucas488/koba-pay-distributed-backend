package ci.architectjuniors.kobapay.transmngt.service.transaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionStatus;
import ci.architectjuniors.kobapay.transmngt.repository.TransactionRepository;
import ci.architectjuniors.kobapay.transmngt.service.LegDraft;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes to this service's transaction table, with each operation in a short transaction.
 *
 * <p>
 * This is a separate bean rather than private service methods because business services call
 * user-wallet-service between writes. Invoking these methods through the Spring proxy opens and
 * closes each transaction independently; self-invocation would bypass the {@code @Transactional}
 * proxy.
 */
@Component
@RequiredArgsConstructor
public class TransactionRecorder {

    private final TransactionRepository transactionRepository;

    /** Records a leg as PENDING so an interrupted remote call remains traceable. */
    @Transactional
    public TransactionEntity open(LegDraft draft) {
        return transactionRepository.save(newEntity(draft));
    }

    /** Opens all legs atomically: either every leg is recorded or none is. */
    @Transactional
    public List<TransactionEntity> openAll(LegDraft... drafts) {
        return transactionRepository.saveAll(java.util.Arrays.stream(drafts).map(TransactionRecorder::newEntity).toList());
    }

    /** Marks a recorded leg as successful and stores the returned balance. */
    @Transactional
    public TransactionEntity markSuccess(Long id, BigDecimal balanceAfter) {
        TransactionEntity transaction = findOrThrow(id);
        transaction.setStatus(TransactionStatus.SUCCESS);
        transaction.setBalanceAfter(balanceAfter);
        return transactionRepository.save(transaction);
    }

    /** Marks a completed leg as reversed after its balance movement has been undone. */
    @Transactional
    public void markReversed(Long id) {
        findOrThrow(id).setReversedAt(Instant.now());
    }

    /** Removes a refused leg because no balance movement occurred. */
    @Transactional
    public void discard(Long id) {
        transactionRepository.deleteById(id);
    }

    /** Builds an entity without database access for reuse in another transaction. */
    public static TransactionEntity newEntity(LegDraft draft) {
        TransactionEntity transaction = new TransactionEntity();
        transaction.setWalletId(draft.walletId());
        transaction.setUserId(draft.userId());
        transaction.setOwnerFirstName(draft.ownerFirstName());
        transaction.setOwnerLastName(draft.ownerLastName());
        transaction.setType(draft.type());
        transaction.setStatus(TransactionStatus.PENDING);
        transaction.setAmount(draft.amount());
        transaction.setDescription(draft.description());
        transaction.setTransferReference(draft.transferReference());
        transaction.setReversalOfTransferReference(draft.reversalOfTransferReference());
        LegDraft.Counterparty other = draft.counterparty();
        if (other != null) {
            transaction.setCounterpartyWalletId(other.walletId());
            transaction.setCounterpartyUserId(other.userId());
            transaction.setCounterpartyFirstName(other.firstName());
            transaction.setCounterpartyLastName(other.lastName());
            transaction.setCounterpartyPhoneNumber(other.phoneNumber());
        }
        return transaction;
    }

    private TransactionEntity findOrThrow(Long id) {
        return transactionRepository.findById(id)
                .orElseThrow(() -> new IllegalStateException("Transaction %d introuvable".formatted(id)));
    }
}

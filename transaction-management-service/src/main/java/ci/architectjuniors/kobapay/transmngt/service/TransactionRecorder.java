package ci.architectjuniors.kobapay.transmngt.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionStatus;
import ci.architectjuniors.kobapay.transmngt.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Écritures en base de notre propre table, chacune dans sa petite transaction.
 *
 * <p>
 * C'est un bean À PART (et non des méthodes privées des services métier) pour une raison précise :
 * les services métier appellent user-wallet-service entre deux écritures, et une transaction
 * JPA ne doit jamais rester ouverte pendant un appel distant. Appelées depuis un autre bean, ces
 * méthodes passent par le proxy Spring et ouvrent/ferment bien leur transaction à chaque appel
 * (un appel à une méthode {@code @Transactional} de la même classe n'aurait aucun effet).
 */
@Component
@RequiredArgsConstructor
public class TransactionRecorder {

    private final TransactionRepository transactionRepository;

    /** Enregistre la jambe en PENDING : si le service plante après l'appel distant, il reste une trace. */
    @Transactional
    public TransactionEntity open(LegDraft draft) {
        return transactionRepository.save(newEntity(draft));
    }

    /** Ouvre plusieurs jambes dans UNE transaction : toutes sont enregistrées, ou aucune. */
    @Transactional
    public List<TransactionEntity> openAll(LegDraft... drafts) {
        return transactionRepository.saveAll(java.util.Arrays.stream(drafts).map(TransactionRecorder::newEntity).toList());
    }

    @Transactional
    public TransactionEntity markSuccess(Long id, BigDecimal balanceAfter) {
        TransactionEntity transaction = findOrThrow(id);
        transaction.setStatus(TransactionStatus.SUCCESS);
        transaction.setBalanceAfter(balanceAfter);
        return transactionRepository.save(transaction);
    }

    /** Marque une jambe aboutie comme annulée (l'argent qu'elle a déplacé a été remis à sa place). */
    @Transactional
    public void markReversed(Long id) {
        findOrThrow(id).setReversedAt(Instant.now());
    }

    /** Supprime une jambe refusée : rien n'a bougé, donc aucune trace à garder. */
    @Transactional
    public void discard(Long id) {
        transactionRepository.deleteById(id);
    }

    /** Pure fonction (pas d'accès base) : réutilisée par TransferReversalRecorder dans sa propre transaction. */
    static TransactionEntity newEntity(LegDraft draft) {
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

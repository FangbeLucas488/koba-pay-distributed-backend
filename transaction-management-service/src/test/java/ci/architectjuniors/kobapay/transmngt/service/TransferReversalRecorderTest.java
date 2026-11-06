package ci.architectjuniors.kobapay.transmngt.service;

import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.AMOUNT;
import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.awa;
import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.leg;
import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.moussa;
import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.transferLeg;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.architectjuniors.kobapay.common.exception.BusinessRuleException;
import ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionStatus;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;
import ci.architectjuniors.kobapay.transmngt.repository.TransactionRepository;
import ci.architectjuniors.kobapay.transmngt.service.transferReversal.TransferReversalRecorder;
import ci.architectjuniors.kobapay.transmngt.service.transferReversal.TransferReversalRecorder.ReversalClaim;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Tests transfer-reversal rules and claim, completion, and release persistence operations. */
@ExtendWith(MockitoExtension.class)
@DisplayName("TransferReversalRecorder")
class TransferReversalRecorderTest {

    private static final UUID TRANSFER = UUID.randomUUID();

    @Mock
    private TransactionRepository repository;

    private TransferReversalRecorder recorder;

    private TransactionEntity debit;
    private TransactionEntity credit;

    @BeforeEach
    void setUp() {
        recorder = new TransferReversalRecorder(repository);
        debit = transferLeg(10L, awa(), TransactionType.WITHDRAWAL, TransactionStatus.SUCCESS, moussa(), TRANSFER);
        credit = transferLeg(11L, moussa(), TransactionType.DEPOSIT, TransactionStatus.SUCCESS, awa(), TRANSFER);
    }

    /** Locks the transfer legs, verifies no reversal exists, and makes the sender's debit the latest transaction. */
    private void givenReversibleTransfer() {
        when(repository.findAllByTransferReferenceForUpdate(TRANSFER)).thenReturn(List.of(debit, credit));
        when(repository.existsByReversalOfTransferReference(TRANSFER)).thenReturn(false);
        when(repository.findFirstByWalletIdOrderByCreatedAtDescIdDesc(1L)).thenReturn(Optional.of(debit));
    }

    // ------------------------------------------------------------------ claim

    @Test
    @DisplayName("claim: creates two linked inverse PENDING legs for a reversible transfer")
    void claim_shouldCreateTwoPendingReversalLegs() {
        givenReversibleTransfer();
        when(repository.save(any(TransactionEntity.class))).thenAnswer(call -> call.getArgument(0));

        ReversalClaim claim = recorder.claim(TRANSFER);

        assertThat(claim.originalDebitId()).isEqualTo(10L);
        assertThat(claim.originalCreditId()).isEqualTo(11L);

        TransactionEntity recipientDebit = claim.recipientDebit();
        TransactionEntity senderRefund = claim.senderRefund();
        assertThat(recipientDebit.getType()).isEqualTo(TransactionType.WITHDRAWAL);
        assertThat(recipientDebit.getWalletId()).isEqualTo(2L);
        assertThat(senderRefund.getType()).isEqualTo(TransactionType.DEPOSIT);
        assertThat(senderRefund.getWalletId()).isEqualTo(1L);
        assertThat(recipientDebit.getStatus()).isEqualTo(TransactionStatus.PENDING);
        assertThat(senderRefund.getStatus()).isEqualTo(TransactionStatus.PENDING);
        assertThat(recipientDebit.getAmount()).isEqualByComparingTo(AMOUNT);
        assertThat(senderRefund.getAmount()).isEqualByComparingTo(AMOUNT);
        assertThat(recipientDebit.getReversalOfTransferReference()).isEqualTo(TRANSFER);
        assertThat(senderRefund.getReversalOfTransferReference()).isEqualTo(TRANSFER);
        assertThat(recipientDebit.getTransferReference())
                .isNotNull()
                .isNotEqualTo(TRANSFER)
                .isEqualTo(senderRefund.getTransferReference());
        assertThat(recipientDebit.getDescription()).isEqualTo("Annulation de transfert");
        assertThat(senderRefund.getCounterpartyUserId()).isEqualTo(20L);
        assertThat(recipientDebit.getCounterpartyUserId()).isEqualTo(10L);
    }

    @Test
    @DisplayName("claim: throws ResourceNotFoundException for an unknown transfer")
    void claim_shouldFailWhenTransferUnknown() {
        when(repository.findAllByTransferReferenceForUpdate(TRANSFER)).thenReturn(List.of());

        assertThatThrownBy(() -> recorder.claim(TRANSFER)).isInstanceOf(ResourceNotFoundException.class);
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("claim: rejects a transfer with only one leg")
    void claim_shouldRefuseWhenLegMissing() {
        when(repository.findAllByTransferReferenceForUpdate(TRANSFER)).thenReturn(List.of(debit));

        assertThatThrownBy(() -> recorder.claim(TRANSFER))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("n'a pas abouti");
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("claim: rejects a transfer with a PENDING leg")
    void claim_shouldRefuseWhenLegNotSuccess() {
        credit.setStatus(TransactionStatus.PENDING);
        when(repository.findAllByTransferReferenceForUpdate(TRANSFER)).thenReturn(List.of(debit, credit));

        assertThatThrownBy(() -> recorder.claim(TRANSFER))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("n'a pas abouti");
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("claim: does not allow reversing a reversal")
    void claim_shouldRefuseReversalOfReversal() {
        debit.setReversalOfTransferReference(UUID.randomUUID());
        when(repository.findAllByTransferReferenceForUpdate(TRANSFER)).thenReturn(List.of(debit, credit));

        assertThatThrownBy(() -> recorder.claim(TRANSFER))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("ne peut pas être annulée");
    }

    @Test
    @DisplayName("claim: rejects a transfer that has already been reversed")
    void claim_shouldRefuseWhenAlreadyReversed() {
        debit.setReversedAt(java.time.Instant.now());
        when(repository.findAllByTransferReferenceForUpdate(TRANSFER)).thenReturn(List.of(debit, credit));

        assertThatThrownBy(() -> recorder.claim(TRANSFER))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("déjà été annulé");
    }

    @Test
    @DisplayName("claim: rejects a transfer with an existing reversal claim")
    void claim_shouldRefuseWhenReversalInProgress() {
        when(repository.findAllByTransferReferenceForUpdate(TRANSFER)).thenReturn(List.of(debit, credit));
        when(repository.existsByReversalOfTransferReference(TRANSFER)).thenReturn(true);

        assertThatThrownBy(() -> recorder.claim(TRANSFER))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("annulation est en cours");
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("claim: only the sender's latest transaction can be reversed")
    void claim_shouldRefuseWhenNotLastTransaction() {
        TransactionEntity later = leg(50L, awa(), TransactionType.DEPOSIT, TransactionStatus.SUCCESS);
        when(repository.findAllByTransferReferenceForUpdate(TRANSFER)).thenReturn(List.of(debit, credit));
        when(repository.existsByReversalOfTransferReference(TRANSFER)).thenReturn(false);
        when(repository.findFirstByWalletIdOrderByCreatedAtDescIdDesc(1L)).thenReturn(Optional.of(later));

        assertThatThrownBy(() -> recorder.claim(TRANSFER))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("dernière transaction");
        verify(repository, never()).save(any());
    }

    // ------------------------------------------------------------------ complete / release

    @Test
    @DisplayName("complete: timestamps both original legs as reversed")
    void complete_shouldMarkBothOriginalLegsReversed() {
        ReversalClaim claim = new ReversalClaim(10L, 11L, leg(200L, moussa(), TransactionType.WITHDRAWAL, TransactionStatus.SUCCESS),
                leg(201L, awa(), TransactionType.DEPOSIT, TransactionStatus.SUCCESS));
        when(repository.findById(10L)).thenReturn(Optional.of(debit));
        when(repository.findById(11L)).thenReturn(Optional.of(credit));

        recorder.complete(claim);

        assertThat(debit.getReversedAt()).isNotNull();
        assertThat(credit.getReversedAt()).isEqualTo(debit.getReversedAt());
    }

    @Test
    @DisplayName("complete: throws IllegalStateException when an original leg is missing")
    void complete_shouldFailWhenOriginalLegMissing() {
        ReversalClaim claim = new ReversalClaim(10L, 11L, leg(200L, moussa(), TransactionType.WITHDRAWAL, TransactionStatus.SUCCESS),
                leg(201L, awa(), TransactionType.DEPOSIT, TransactionStatus.SUCCESS));
        when(repository.findById(10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> recorder.complete(claim)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("release: deletes both claim legs")
    void release_shouldDeleteReservationLegs() {
        ReversalClaim claim = new ReversalClaim(10L, 11L, leg(200L, moussa(), TransactionType.WITHDRAWAL, TransactionStatus.PENDING),
                leg(201L, awa(), TransactionType.DEPOSIT, TransactionStatus.PENDING));

        recorder.release(claim);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Iterable<Long>> ids = ArgumentCaptor.forClass(Iterable.class);
        verify(repository).deleteAllById(ids.capture());
        assertThat(ids.getValue()).containsExactlyInAnyOrder(200L, 201L);
    }
}

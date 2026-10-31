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

import ci.architectjuniors.kobapay.transmngt.exception.BusinessRuleException;
import ci.architectjuniors.kobapay.transmngt.exception.ResourceNotFoundException;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionStatus;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;
import ci.architectjuniors.kobapay.transmngt.repository.TransactionRepository;
import ci.architectjuniors.kobapay.transmngt.service.TransferReversalRecorder.ReversalClaim;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Règles métier de l'annulation d'un transfert et écritures de réservation / finalisation / libération. */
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

    /** Transfert verrouillé, jambes présentes, aucune annulation existante, débit = dernière transaction de l'expéditeur. */
    private void givenReversibleTransfer() {
        when(repository.findAllByTransferReferenceForUpdate(TRANSFER)).thenReturn(List.of(debit, credit));
        when(repository.existsByReversalOfTransferReference(TRANSFER)).thenReturn(false);
        when(repository.findFirstByWalletIdOrderByCreatedAtDescIdDesc(1L)).thenReturn(Optional.of(debit));
    }

    // ------------------------------------------------------------------ claim

    @Test
    @DisplayName("claim: transfert réversible, crée deux jambes PENDING inverses liées par une nouvelle référence")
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
    @DisplayName("claim: transfert inconnu, ResourceNotFoundException")
    void claim_shouldFailWhenTransferUnknown() {
        when(repository.findAllByTransferReferenceForUpdate(TRANSFER)).thenReturn(List.of());

        assertThatThrownBy(() -> recorder.claim(TRANSFER)).isInstanceOf(ResourceNotFoundException.class);
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("claim: une seule jambe retrouvée (transfert incomplet), refus")
    void claim_shouldRefuseWhenLegMissing() {
        when(repository.findAllByTransferReferenceForUpdate(TRANSFER)).thenReturn(List.of(debit));

        assertThatThrownBy(() -> recorder.claim(TRANSFER))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("n'a pas abouti");
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("claim: une jambe encore PENDING (transfert non terminé), refus")
    void claim_shouldRefuseWhenLegNotSuccess() {
        credit.setStatus(TransactionStatus.PENDING);
        when(repository.findAllByTransferReferenceForUpdate(TRANSFER)).thenReturn(List.of(debit, credit));

        assertThatThrownBy(() -> recorder.claim(TRANSFER))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("n'a pas abouti");
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("claim: on ne peut pas annuler une annulation")
    void claim_shouldRefuseReversalOfReversal() {
        debit.setReversalOfTransferReference(UUID.randomUUID());
        when(repository.findAllByTransferReferenceForUpdate(TRANSFER)).thenReturn(List.of(debit, credit));

        assertThatThrownBy(() -> recorder.claim(TRANSFER))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("ne peut pas être annulée");
    }

    @Test
    @DisplayName("claim: transfert déjà annulé (reversedAt posé), refus")
    void claim_shouldRefuseWhenAlreadyReversed() {
        debit.setReversedAt(java.time.Instant.now());
        when(repository.findAllByTransferReferenceForUpdate(TRANSFER)).thenReturn(List.of(debit, credit));

        assertThatThrownBy(() -> recorder.claim(TRANSFER))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("déjà été annulé");
    }

    @Test
    @DisplayName("claim: une annulation est déjà en cours (jambes de réservation existantes), refus")
    void claim_shouldRefuseWhenReversalInProgress() {
        when(repository.findAllByTransferReferenceForUpdate(TRANSFER)).thenReturn(List.of(debit, credit));
        when(repository.existsByReversalOfTransferReference(TRANSFER)).thenReturn(true);

        assertThatThrownBy(() -> recorder.claim(TRANSFER))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("annulation est en cours");
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("claim: seule la dernière transaction de l'expéditeur peut être annulée")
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
    @DisplayName("complete: horodate les deux jambes d'origine comme annulées")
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
    @DisplayName("complete: jambe d'origine disparue, IllegalStateException")
    void complete_shouldFailWhenOriginalLegMissing() {
        ReversalClaim claim = new ReversalClaim(10L, 11L, leg(200L, moussa(), TransactionType.WITHDRAWAL, TransactionStatus.SUCCESS),
                leg(201L, awa(), TransactionType.DEPOSIT, TransactionStatus.SUCCESS));
        when(repository.findById(10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> recorder.complete(claim)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("release: supprime les deux jambes de réservation")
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

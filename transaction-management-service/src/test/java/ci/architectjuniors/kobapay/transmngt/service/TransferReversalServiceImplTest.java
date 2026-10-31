package ci.architectjuniors.kobapay.transmngt.service;

import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.awa;
import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.moussa;
import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.response;
import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.transferLeg;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.UUID;

import ci.architectjuniors.kobapay.transmngt.exception.BusinessRuleException;
import ci.architectjuniors.kobapay.transmngt.exception.InsufficientBalanceException;
import ci.architectjuniors.kobapay.transmngt.exception.UserWalletUnavailableException;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionResponse;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionStatus;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;
import ci.architectjuniors.kobapay.transmngt.model.mapper.TransactionMapper;
import ci.architectjuniors.kobapay.transmngt.service.TransferReversalRecorder.ReversalClaim;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Orchestration de l'annulation : réserver, reprendre chez le destinataire, rembourser, finaliser. */
@ExtendWith(MockitoExtension.class)
@DisplayName("TransferReversalServiceImpl")
class TransferReversalServiceImplTest {

    private static final UUID TRANSFER = UUID.randomUUID();
    private static final UUID REVERSAL = UUID.randomUUID();

    @Mock
    private TransferReversalRecorder reversalRecorder;
    @Mock
    private WalletMovementExecutor executor;
    @Mock
    private LegCompensator compensator;
    @Mock
    private TransactionMapper mapper;

    private TransferReversalServiceImpl service;

    private TransactionEntity recipientDebit;
    private TransactionEntity senderRefund;
    private ReversalClaim claim;

    @BeforeEach
    void setUp() {
        service = new TransferReversalServiceImpl(reversalRecorder, executor, compensator, mapper);
        recipientDebit = reversalLeg(200L, moussa(), TransactionType.WITHDRAWAL, TransactionStatus.PENDING, awa());
        senderRefund = reversalLeg(201L, awa(), TransactionType.DEPOSIT, TransactionStatus.PENDING, moussa());
        claim = new ReversalClaim(10L, 11L, recipientDebit, senderRefund);
        when(reversalRecorder.claim(TRANSFER)).thenReturn(claim);
    }

    private TransactionEntity reversalLeg(Long id, ci.architectjuniors.kobapay.transmngt.model.dto.WalletView owner,
            TransactionType type, TransactionStatus status, ci.architectjuniors.kobapay.transmngt.model.dto.WalletView other) {
        TransactionEntity leg = transferLeg(id, owner, type, status, other, REVERSAL);
        leg.setReversalOfTransferReference(TRANSFER);
        return leg;
    }

    @Test
    @DisplayName("reverse: réserve, reprend l'argent au destinataire, rembourse l'expéditeur, finalise, renvoie le remboursement")
    void reverse_shouldRunAllStepsInOrder() {
        TransactionEntity debitDone = reversalLeg(200L, moussa(), TransactionType.WITHDRAWAL, TransactionStatus.SUCCESS, awa());
        TransactionEntity refundDone = reversalLeg(201L, awa(), TransactionType.DEPOSIT, TransactionStatus.SUCCESS, moussa());
        TransactionResponse expected = response(201L);
        when(executor.execute(recipientDebit)).thenReturn(debitDone);
        when(executor.execute(senderRefund)).thenReturn(refundDone);
        when(mapper.toResponse(refundDone)).thenReturn(expected);

        TransactionResponse result = service.reverse(TRANSFER);

        assertThat(result).isSameAs(expected);
        InOrder order = inOrder(reversalRecorder, executor);
        order.verify(reversalRecorder).claim(TRANSFER);
        order.verify(executor).execute(recipientDebit);
        order.verify(executor).execute(senderRefund);
        order.verify(reversalRecorder).complete(claim);
        verify(reversalRecorder, never()).release(any());
        verifyNoInteractions(compensator);
    }

    @Test
    @DisplayName("reverse: les règles métier du claim (déjà annulé, pas la dernière...) arrêtent tout")
    void reverse_shouldStopWhenClaimRefused() {
        when(reversalRecorder.claim(TRANSFER)).thenThrow(new BusinessRuleException("Ce transfert a déjà été annulé"));

        assertThatThrownBy(() -> service.reverse(TRANSFER)).isInstanceOf(BusinessRuleException.class);

        verifyNoInteractions(executor, compensator, mapper);
    }

    @Test
    @DisplayName("reverse: le destinataire n'a plus l'argent, la réservation est libérée et rien n'est remboursé")
    void reverse_shouldReleaseClaimWhenRecipientCannotPay() {
        when(executor.execute(recipientDebit)).thenThrow(new InsufficientBalanceException("Solde insuffisant"));

        assertThatThrownBy(() -> service.reverse(TRANSFER)).isInstanceOf(InsufficientBalanceException.class);

        verify(reversalRecorder).release(claim);
        verify(executor, never()).execute(senderRefund);
        verify(reversalRecorder, never()).complete(any());
        verifyNoInteractions(compensator);
    }

    @Test
    @DisplayName("reverse: reprise à résultat inconnu, la réservation est conservée (PENDING, rejouable)")
    void reverse_shouldKeepClaimWhenTakeBackOutcomeUnknown() {
        when(executor.execute(recipientDebit)).thenThrow(new UserWalletUnavailableException(null));

        assertThatThrownBy(() -> service.reverse(TRANSFER)).isInstanceOf(UserWalletUnavailableException.class);

        verify(reversalRecorder, never()).release(any());
        verify(reversalRecorder, never()).complete(any());
        verify(executor, never()).execute(senderRefund);
    }

    @Test
    @DisplayName("reverse: remboursement refusé, l'argent repris au destinataire lui est rendu")
    void reverse_shouldCompensateRecipientWhenRefundRefused() {
        TransactionEntity debitDone = reversalLeg(200L, moussa(), TransactionType.WITHDRAWAL, TransactionStatus.SUCCESS, awa());
        when(executor.execute(recipientDebit)).thenReturn(debitDone);
        when(executor.execute(senderRefund)).thenThrow(new BusinessRuleException("Portefeuille bloqué"));

        assertThatThrownBy(() -> service.reverse(TRANSFER)).isInstanceOf(BusinessRuleException.class);

        verify(compensator).undo(debitDone, REVERSAL);
        verify(reversalRecorder, never()).complete(any());
    }

    @Test
    @DisplayName("reverse: remboursement à résultat inconnu, pas de compensation ni de finalisation")
    void reverse_shouldNotCompensateWhenRefundOutcomeUnknown() {
        TransactionEntity debitDone = reversalLeg(200L, moussa(), TransactionType.WITHDRAWAL, TransactionStatus.SUCCESS, awa());
        when(executor.execute(recipientDebit)).thenReturn(debitDone);
        when(executor.execute(senderRefund)).thenThrow(new UserWalletUnavailableException(null));

        assertThatThrownBy(() -> service.reverse(TRANSFER)).isInstanceOf(UserWalletUnavailableException.class);

        verifyNoInteractions(compensator);
        verify(reversalRecorder, never()).complete(any());
        verify(reversalRecorder, never()).release(any());
    }
}

package ci.architectjuniors.kobapay.transmngt.service;

import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.AMOUNT;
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

import java.util.List;
import java.util.UUID;

import ci.architectjuniors.kobapay.transmngt.exception.BusinessRuleException;
import ci.architectjuniors.kobapay.transmngt.exception.InsufficientBalanceException;
import ci.architectjuniors.kobapay.transmngt.exception.UserWalletUnavailableException;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionResponse;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransferRequest;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionStatus;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;
import ci.architectjuniors.kobapay.transmngt.model.mapper.TransactionMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Saga du transfert : débit, crédit, compensation. Tous les collaborateurs sont des mocks. */
@ExtendWith(MockitoExtension.class)
@DisplayName("TransferServiceImpl")
class TransferServiceImplTest {

    private static final Long SENDER_USER_ID = 10L;
    private static final TransferRequest REQUEST = new TransferRequest("0712345678", AMOUNT);

    @Mock
    private UserWalletClient userWalletClient;
    @Mock
    private TransactionRecorder recorder;
    @Mock
    private WalletMovementExecutor executor;
    @Mock
    private LegCompensator compensator;
    @Mock
    private TransactionMapper mapper;

    private TransferServiceImpl service;

    private TransactionEntity debitLeg;
    private TransactionEntity creditLeg;

    @BeforeEach
    void setUp() {
        service = new TransferServiceImpl(userWalletClient, recorder, executor, compensator, mapper);
        debitLeg = transferLeg(100L, awa(), TransactionType.WITHDRAWAL, TransactionStatus.PENDING, moussa(), UUID.randomUUID());
        creditLeg = transferLeg(101L, moussa(), TransactionType.DEPOSIT, TransactionStatus.PENDING, awa(), UUID.randomUUID());
    }

    /** Wallets résolus et jambes ouvertes : le point de départ de tous les scénarios qui dépassent les vérifications. */
    private void givenLegsOpened() {
        when(userWalletClient.getWalletByUserId(SENDER_USER_ID)).thenReturn(awa());
        when(userWalletClient.getWalletByPhoneNumber("0712345678")).thenReturn(moussa());
        when(recorder.openAll(any(LegDraft.class), any(LegDraft.class))).thenReturn(List.of(debitLeg, creditLeg));
    }

    @Test
    @DisplayName("transfer: ouvre deux jambes liées, débite puis crédite, et renvoie la jambe de l'expéditeur")
    void transfer_shouldDebitThenCredit() {
        givenLegsOpened();
        TransactionEntity debitDone = transferLeg(100L, awa(), TransactionType.WITHDRAWAL, TransactionStatus.SUCCESS, moussa(), UUID.randomUUID());
        TransactionResponse expected = response(100L);
        when(executor.execute(debitLeg)).thenReturn(debitDone);
        when(executor.execute(creditLeg)).thenReturn(creditLeg);
        when(mapper.toResponse(debitDone)).thenReturn(expected);

        TransactionResponse result = service.transfer(SENDER_USER_ID, REQUEST);

        assertThat(result).isSameAs(expected);
        InOrder order = inOrder(executor);
        order.verify(executor).execute(debitLeg);
        order.verify(executor).execute(creditLeg);
        verify(compensator, never()).undo(any(), any());
        verify(recorder, never()).discard(any());
    }

    @Test
    @DisplayName("transfer: les deux jambes décrivent bien débit/crédit, montant, contrepartie et référence commune")
    void transfer_shouldDescribeBothLegs() {
        givenLegsOpened();
        when(executor.execute(any())).thenReturn(debitLeg);
        when(mapper.toResponse(any())).thenReturn(response(100L));

        service.transfer(SENDER_USER_ID, REQUEST);

        ArgumentCaptor<LegDraft> drafts = ArgumentCaptor.forClass(LegDraft.class);
        verify(recorder).openAll(drafts.capture(), drafts.capture());
        LegDraft debit = drafts.getAllValues().get(0);
        LegDraft credit = drafts.getAllValues().get(1);

        assertThat(debit.type()).isEqualTo(TransactionType.WITHDRAWAL);
        assertThat(debit.walletId()).isEqualTo(1L);
        assertThat(debit.userId()).isEqualTo(10L);
        assertThat(debit.counterparty().userId()).isEqualTo(20L);
        assertThat(debit.counterparty().phoneNumber()).isEqualTo("+2250712345678");

        assertThat(credit.type()).isEqualTo(TransactionType.DEPOSIT);
        assertThat(credit.walletId()).isEqualTo(2L);
        assertThat(credit.counterparty().userId()).isEqualTo(10L);

        assertThat(debit.amount()).isEqualByComparingTo(AMOUNT);
        assertThat(credit.amount()).isEqualByComparingTo(AMOUNT);
        assertThat(debit.transferReference()).isNotNull().isEqualTo(credit.transferReference());
        assertThat(debit.reversalOfTransferReference()).isNull();
    }

    @Test
    @DisplayName("transfer: le destinataire est cherché par son numéro tel que saisi (user-wallet-service le normalise)")
    void transfer_shouldLookUpRecipientByRawPhone() {
        givenLegsOpened();
        when(executor.execute(any())).thenReturn(debitLeg);
        when(mapper.toResponse(any())).thenReturn(response(100L));

        service.transfer(SENDER_USER_ID, REQUEST);

        verify(userWalletClient).getWalletByPhoneNumber("0712345678");
    }

    @Test
    @DisplayName("transfer: refuse un transfert à soi-même avant toute écriture")
    void transfer_shouldRejectSelfTransfer() {
        when(userWalletClient.getWalletByUserId(SENDER_USER_ID)).thenReturn(awa());
        when(userWalletClient.getWalletByPhoneNumber("0712345678")).thenReturn(awa());

        assertThatThrownBy(() -> service.transfer(SENDER_USER_ID, REQUEST))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("vous-même");

        verifyNoInteractions(recorder, executor, compensator);
    }

    @Test
    @DisplayName("transfer: destinataire inconnu, aucune écriture")
    void transfer_shouldStopWhenRecipientUnknown() {
        when(userWalletClient.getWalletByUserId(SENDER_USER_ID)).thenReturn(awa());
        when(userWalletClient.getWalletByPhoneNumber("0712345678"))
                .thenThrow(new BusinessRuleException("Aucun compte KobaPay ne correspond à ce numéro"));

        assertThatThrownBy(() -> service.transfer(SENDER_USER_ID, REQUEST)).isInstanceOf(BusinessRuleException.class);

        verifyNoInteractions(recorder, executor, compensator);
    }

    @Test
    @DisplayName("transfer: débit refusé (solde insuffisant), la jambe de crédit est abandonnée et le crédit jamais tenté")
    void transfer_shouldDiscardCreditLegWhenDebitRefused() {
        givenLegsOpened();
        when(executor.execute(debitLeg)).thenThrow(new InsufficientBalanceException("Solde insuffisant"));

        assertThatThrownBy(() -> service.transfer(SENDER_USER_ID, REQUEST))
                .isInstanceOf(InsufficientBalanceException.class);

        verify(recorder).discard(101L);
        verify(executor, never()).execute(creditLeg);
        verify(compensator, never()).undo(any(), any());
    }

    @Test
    @DisplayName("transfer: débit à résultat inconnu, les deux jambes restent PENDING (rien n'est abandonné ni compensé)")
    void transfer_shouldKeepLegsWhenDebitOutcomeUnknown() {
        givenLegsOpened();
        when(executor.execute(debitLeg)).thenThrow(new UserWalletUnavailableException(null));

        assertThatThrownBy(() -> service.transfer(SENDER_USER_ID, REQUEST))
                .isInstanceOf(UserWalletUnavailableException.class);

        verify(recorder, never()).discard(any());
        verify(executor, never()).execute(creditLeg);
        verify(compensator, never()).undo(any(), any());
    }

    @Test
    @DisplayName("transfer: crédit refusé, le débit est compensé avec la référence du transfert puis l'erreur remonte")
    void transfer_shouldCompensateWhenCreditRefused() {
        givenLegsOpened();
        TransactionEntity debitDone = transferLeg(100L, awa(), TransactionType.WITHDRAWAL, TransactionStatus.SUCCESS, moussa(), UUID.randomUUID());
        when(executor.execute(debitLeg)).thenReturn(debitDone);
        when(executor.execute(creditLeg)).thenThrow(new BusinessRuleException("Portefeuille bloqué"));

        assertThatThrownBy(() -> service.transfer(SENDER_USER_ID, REQUEST))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Portefeuille bloqué");

        ArgumentCaptor<UUID> reference = ArgumentCaptor.forClass(UUID.class);
        verify(compensator).undo(org.mockito.ArgumentMatchers.eq(debitDone), reference.capture());
        ArgumentCaptor<LegDraft> drafts = ArgumentCaptor.forClass(LegDraft.class);
        verify(recorder).openAll(drafts.capture(), drafts.capture());
        assertThat(reference.getValue()).isEqualTo(drafts.getAllValues().get(0).transferReference());
    }

    @Test
    @DisplayName("transfer: crédit à résultat inconnu, pas de compensation (il a peut-être abouti) et la jambe reste PENDING")
    void transfer_shouldNotCompensateWhenCreditOutcomeUnknown() {
        givenLegsOpened();
        TransactionEntity debitDone = transferLeg(100L, awa(), TransactionType.WITHDRAWAL, TransactionStatus.SUCCESS, moussa(), UUID.randomUUID());
        when(executor.execute(debitLeg)).thenReturn(debitDone);
        when(executor.execute(creditLeg)).thenThrow(new UserWalletUnavailableException(null));

        assertThatThrownBy(() -> service.transfer(SENDER_USER_ID, REQUEST))
                .isInstanceOf(UserWalletUnavailableException.class);

        verify(compensator, never()).undo(any(), any());
        verify(recorder, never()).discard(any());
    }

    @Test
    @DisplayName("transfer: l'expéditeur sans portefeuille remonte l'erreur du client, rien n'est écrit")
    void transfer_shouldStopWhenSenderWalletMissing() {
        when(userWalletClient.getWalletByUserId(SENDER_USER_ID))
                .thenThrow(new ci.architectjuniors.kobapay.transmngt.exception.ResourceNotFoundException("Portefeuille", 10L));

        assertThatThrownBy(() -> service.transfer(SENDER_USER_ID, REQUEST))
                .isInstanceOf(ci.architectjuniors.kobapay.transmngt.exception.ResourceNotFoundException.class);

        verifyNoInteractions(recorder, executor, compensator);
        verify(userWalletClient, never()).getWalletByPhoneNumber(any());
    }
}

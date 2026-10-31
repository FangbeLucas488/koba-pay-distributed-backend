package ci.architectjuniors.kobapay.transmngt.service;

import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.AMOUNT;
import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.awa;
import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.leg;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

import java.math.BigDecimal;

import ci.architectjuniors.kobapay.transmngt.exception.InsufficientBalanceException;
import ci.architectjuniors.kobapay.transmngt.exception.ResourceNotFoundException;
import ci.architectjuniors.kobapay.transmngt.exception.UserWalletUnavailableException;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionStatus;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Traduction du résultat d'un appel distant en état de transaction : succès, refus définitif, résultat inconnu. */
@ExtendWith(MockitoExtension.class)
@DisplayName("WalletMovementExecutor")
class WalletMovementExecutorTest {

    @Mock
    private UserWalletClient client;
    @Mock
    private TransactionRecorder recorder;

    private WalletMovementExecutor executor;

    @BeforeEach
    void setUp() {
        executor = new WalletMovementExecutor(client, recorder);
    }

    @Test
    @DisplayName("DEPOSIT: appelle credit avec la référence de la jambe puis la marque SUCCESS avec le solde obtenu")
    void execute_shouldCreditDeposit() {
        TransactionEntity pending = leg(100L, awa(), TransactionType.DEPOSIT, TransactionStatus.PENDING);
        TransactionEntity done = leg(100L, awa(), TransactionType.DEPOSIT, TransactionStatus.SUCCESS);
        when(client.credit(1L, AMOUNT, pending.getReference())).thenReturn(new BigDecimal("20000"));
        when(recorder.markSuccess(100L, new BigDecimal("20000"))).thenReturn(done);

        assertThat(executor.execute(pending)).isSameAs(done);

        verify(client, never()).debit(any(), any(), any());
    }

    @Test
    @DisplayName("WITHDRAWAL: appelle debit avec la référence de la jambe puis la marque SUCCESS")
    void execute_shouldDebitWithdrawal() {
        TransactionEntity pending = leg(100L, awa(), TransactionType.WITHDRAWAL, TransactionStatus.PENDING);
        TransactionEntity done = leg(100L, awa(), TransactionType.WITHDRAWAL, TransactionStatus.SUCCESS);
        when(client.debit(1L, AMOUNT, pending.getReference())).thenReturn(new BigDecimal("10000"));
        when(recorder.markSuccess(100L, new BigDecimal("10000"))).thenReturn(done);

        assertThat(executor.execute(pending)).isSameAs(done);

        verify(client, never()).credit(any(), any(), any());
    }

    @Test
    @DisplayName("refus définitif: la ligne est supprimée et l'exception remonte")
    void execute_shouldDiscardLegOnRefusal() {
        TransactionEntity pending = leg(100L, awa(), TransactionType.WITHDRAWAL, TransactionStatus.PENDING);
        when(client.debit(1L, AMOUNT, pending.getReference())).thenThrow(new InsufficientBalanceException("Solde insuffisant"));

        assertThatThrownBy(() -> executor.execute(pending)).isInstanceOf(InsufficientBalanceException.class);

        verify(recorder).discard(100L);
        verify(recorder, never()).markSuccess(any(), any());
    }

    @Test
    @DisplayName("portefeuille inconnu (404): traité comme un refus, la ligne est supprimée")
    void execute_shouldDiscardLegWhenWalletUnknown() {
        TransactionEntity pending = leg(100L, awa(), TransactionType.DEPOSIT, TransactionStatus.PENDING);
        when(client.credit(1L, AMOUNT, pending.getReference())).thenThrow(new ResourceNotFoundException("Portefeuille", 1L));

        assertThatThrownBy(() -> executor.execute(pending)).isInstanceOf(ResourceNotFoundException.class);

        verify(recorder).discard(100L);
    }

    @Test
    @DisplayName("service injoignable: résultat inconnu, la ligne reste PENDING (ni supprimée, ni finalisée)")
    void execute_shouldKeepPendingWhenOutcomeUnknown() {
        TransactionEntity pending = leg(100L, awa(), TransactionType.DEPOSIT, TransactionStatus.PENDING);
        when(client.credit(1L, AMOUNT, pending.getReference())).thenThrow(new UserWalletUnavailableException(null));

        assertThatThrownBy(() -> executor.execute(pending)).isInstanceOf(UserWalletUnavailableException.class);

        verifyNoInteractions(recorder);
    }
}

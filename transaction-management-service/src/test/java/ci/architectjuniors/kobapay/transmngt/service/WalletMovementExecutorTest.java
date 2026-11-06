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

import ci.architectjuniors.kobapay.common.exception.InsufficientBalanceException;
import ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException;
import ci.architectjuniors.kobapay.transmngt.exception.UserWalletUnavailableException;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionStatus;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;
import ci.architectjuniors.kobapay.transmngt.service.transaction.TransactionRecorder;
import ci.architectjuniors.kobapay.transmngt.service.user.UserWalletClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Tests how remote call outcomes map to transaction status: success, refusal, or unknown. */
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
    @DisplayName("DEPOSIT: calls credit with the leg reference and marks it SUCCESS with the returned balance")
    void execute_shouldCreditDeposit() {
        TransactionEntity pending = leg(100L, awa(), TransactionType.DEPOSIT, TransactionStatus.PENDING);
        TransactionEntity done = leg(100L, awa(), TransactionType.DEPOSIT, TransactionStatus.SUCCESS);
        when(client.credit(1L, AMOUNT, pending.getReference())).thenReturn(new BigDecimal("20000"));
        when(recorder.markSuccess(100L, new BigDecimal("20000"))).thenReturn(done);

        assertThat(executor.execute(pending)).isSameAs(done);

        verify(client, never()).debit(any(), any(), any());
    }

    @Test
    @DisplayName("WITHDRAWAL: calls debit with the leg reference and marks it SUCCESS")
    void execute_shouldDebitWithdrawal() {
        TransactionEntity pending = leg(100L, awa(), TransactionType.WITHDRAWAL, TransactionStatus.PENDING);
        TransactionEntity done = leg(100L, awa(), TransactionType.WITHDRAWAL, TransactionStatus.SUCCESS);
        when(client.debit(1L, AMOUNT, pending.getReference())).thenReturn(new BigDecimal("10000"));
        when(recorder.markSuccess(100L, new BigDecimal("10000"))).thenReturn(done);

        assertThat(executor.execute(pending)).isSameAs(done);

        verify(client, never()).credit(any(), any(), any());
    }

    @Test
    @DisplayName("definitive refusal: deletes the row and propagates the exception")
    void execute_shouldDiscardLegOnRefusal() {
        TransactionEntity pending = leg(100L, awa(), TransactionType.WITHDRAWAL, TransactionStatus.PENDING);
        when(client.debit(1L, AMOUNT, pending.getReference())).thenThrow(new InsufficientBalanceException("Solde insuffisant"));

        assertThatThrownBy(() -> executor.execute(pending)).isInstanceOf(InsufficientBalanceException.class);

        verify(recorder).discard(100L);
        verify(recorder, never()).markSuccess(any(), any());
    }

    @Test
    @DisplayName("unknown wallet (404): treats the response as a refusal and deletes the row")
    void execute_shouldDiscardLegWhenWalletUnknown() {
        TransactionEntity pending = leg(100L, awa(), TransactionType.DEPOSIT, TransactionStatus.PENDING);
        when(client.credit(1L, AMOUNT, pending.getReference())).thenThrow(new ResourceNotFoundException("Portefeuille", 1L));

        assertThatThrownBy(() -> executor.execute(pending)).isInstanceOf(ResourceNotFoundException.class);

        verify(recorder).discard(100L);
    }

    @Test
    @DisplayName("unreachable service: keeps the row PENDING after an unknown outcome")
    void execute_shouldKeepPendingWhenOutcomeUnknown() {
        TransactionEntity pending = leg(100L, awa(), TransactionType.DEPOSIT, TransactionStatus.PENDING);
        when(client.credit(1L, AMOUNT, pending.getReference())).thenThrow(new UserWalletUnavailableException(null));

        assertThatThrownBy(() -> executor.execute(pending)).isInstanceOf(UserWalletUnavailableException.class);

        verifyNoInteractions(recorder);
    }
}

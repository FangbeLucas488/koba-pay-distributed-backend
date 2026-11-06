package ci.architectjuniors.kobapay.transmngt.service;

import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.AMOUNT;
import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.awa;
import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.leg;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;

import ci.architectjuniors.kobapay.transmngt.exception.UserWalletUnavailableException;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionStatus;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;
import ci.architectjuniors.kobapay.transmngt.service.transaction.TransactionRecorder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Tests refund-based compensation when a transfer step fails. */
@ExtendWith(MockitoExtension.class)
@DisplayName("LegCompensator")
class LegCompensatorTest {

    private static final UUID CANCELLED = UUID.randomUUID();

    @Mock
    private TransactionRecorder recorder;
    @Mock
    private WalletMovementExecutor executor;

    private LegCompensator compensator;
    private TransactionEntity succeededDebit;

    @BeforeEach
    void setUp() {
        compensator = new LegCompensator(recorder, executor);
        succeededDebit = leg(100L, awa(), TransactionType.WITHDRAWAL, TransactionStatus.SUCCESS);
    }

    @Test
    @DisplayName("undo: opens and executes a refund deposit, then marks the original leg as reversed")
    void undo_shouldRefundThenMarkReversed() {
        TransactionEntity refund = leg(300L, awa(), TransactionType.DEPOSIT, TransactionStatus.PENDING);
        when(recorder.open(any(LegDraft.class))).thenReturn(refund);

        compensator.undo(succeededDebit, CANCELLED);

        ArgumentCaptor<LegDraft> draft = ArgumentCaptor.forClass(LegDraft.class);
        verify(recorder).open(draft.capture());
        assertThat(draft.getValue().type()).isEqualTo(TransactionType.DEPOSIT);
        assertThat(draft.getValue().walletId()).isEqualTo(1L);
        assertThat(draft.getValue().amount()).isEqualByComparingTo(AMOUNT);
        assertThat(draft.getValue().reversalOfTransferReference()).isEqualTo(CANCELLED);
        assertThat(draft.getValue().description()).contains("Remboursement");
        verify(executor).execute(refund);
        verify(recorder).markReversed(100L);
    }

    @Test
    @DisplayName("undo: never throws or marks the original leg as reversed when the refund fails")
    void undo_shouldSwallowFailure() {
        TransactionEntity refund = leg(300L, awa(), TransactionType.DEPOSIT, TransactionStatus.PENDING);
        when(recorder.open(any(LegDraft.class))).thenReturn(refund);
        when(executor.execute(refund)).thenThrow(new UserWalletUnavailableException(null));

        assertThatCode(() -> compensator.undo(succeededDebit, CANCELLED)).doesNotThrowAnyException();

        verify(recorder, never()).markReversed(any());
    }

    @Test
    @DisplayName("undo: does not mask the caller's original error when recording the refund fails")
    void undo_shouldSwallowRecorderFailure() {
        when(recorder.open(any(LegDraft.class))).thenThrow(new IllegalStateException("base indisponible"));

        assertThatCode(() -> compensator.undo(succeededDebit, CANCELLED)).doesNotThrowAnyException();

        verify(executor, never()).execute(any());
    }
}

package ci.architectjuniors.kobapay.transmngt.service;

import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.AMOUNT;
import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.awa;
import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.leg;
import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.moussa;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionStatus;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;
import ci.architectjuniors.kobapay.transmngt.repository.TransactionRepository;
import ci.architectjuniors.kobapay.transmngt.service.transaction.TransactionRecorder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Tests transaction-leg persistence and status transitions. */
@ExtendWith(MockitoExtension.class)
@DisplayName("TransactionRecorder")
class TransactionRecorderTest {

    @Mock
    private TransactionRepository repository;

    private TransactionRecorder recorder;

    @BeforeEach
    void setUp() {
        recorder = new TransactionRecorder(repository);
    }

    @Test
    @DisplayName("open: records a PENDING leg with copied owner, amount, and description")
    void open_shouldSavePendingLeg() {
        when(repository.save(any(TransactionEntity.class))).thenAnswer(call -> call.getArgument(0));

        TransactionEntity saved = recorder.open(LegDraft.regular(awa(), TransactionType.DEPOSIT, AMOUNT, "Dépôt"));

        assertThat(saved.getStatus()).isEqualTo(TransactionStatus.PENDING);
        assertThat(saved.getBalanceAfter()).isNull();
        assertThat(saved.getWalletId()).isEqualTo(1L);
        assertThat(saved.getUserId()).isEqualTo(10L);
        assertThat(saved.getOwnerFirstName()).isEqualTo("Awa");
        assertThat(saved.getOwnerLastName()).isEqualTo("Kouassi");
        assertThat(saved.getType()).isEqualTo(TransactionType.DEPOSIT);
        assertThat(saved.getAmount()).isEqualByComparingTo(AMOUNT);
        assertThat(saved.getDescription()).isEqualTo("Dépôt");
        assertThat(saved.getReference()).isNotNull();
        assertThat(saved.getCounterpartyUserId()).isNull();
    }

    @Test
    @DisplayName("open: copies the counterparty and transfer reference onto a transfer leg")
    void open_shouldCopyCounterpartyAndTransferReference() {
        UUID transfer = UUID.randomUUID();
        when(repository.save(any(TransactionEntity.class))).thenAnswer(call -> call.getArgument(0));

        TransactionEntity saved = recorder.open(
                LegDraft.transferLeg(awa(), TransactionType.WITHDRAWAL, AMOUNT, moussa(), transfer));

        assertThat(saved.getTransferReference()).isEqualTo(transfer);
        assertThat(saved.getCounterpartyWalletId()).isEqualTo(2L);
        assertThat(saved.getCounterpartyUserId()).isEqualTo(20L);
        assertThat(saved.getCounterpartyFirstName()).isEqualTo("Moussa");
        assertThat(saved.getCounterpartyLastName()).isEqualTo("Traoré");
        assertThat(saved.getCounterpartyPhoneNumber()).isEqualTo("+2250712345678");
    }

    @Test
    @DisplayName("open: assigns each leg its own reference as an idempotency key")
    void open_shouldGenerateDistinctReferences() {
        LegDraft draft = LegDraft.regular(awa(), TransactionType.DEPOSIT, AMOUNT, null);

        assertThat(TransactionRecorder.newEntity(draft).getReference())
                .isNotEqualTo(TransactionRecorder.newEntity(draft).getReference());
    }

    @Test
    @DisplayName("openAll: records every leg as PENDING in one call")
    void openAll_shouldSaveAllLegsTogether() {
        UUID transfer = UUID.randomUUID();
        when(repository.saveAll(any())).thenAnswer(call -> call.getArgument(0));

        List<TransactionEntity> saved = recorder.openAll(
                LegDraft.transferLeg(awa(), TransactionType.WITHDRAWAL, AMOUNT, moussa(), transfer),
                LegDraft.transferLeg(moussa(), TransactionType.DEPOSIT, AMOUNT, awa(), transfer));

        assertThat(saved).hasSize(2);
        assertThat(saved).extracting(TransactionEntity::getType)
                .containsExactly(TransactionType.WITHDRAWAL, TransactionType.DEPOSIT);
        assertThat(saved).allMatch(t -> t.getStatus() == TransactionStatus.PENDING);
        assertThat(saved).allMatch(t -> transfer.equals(t.getTransferReference()));
    }

    @Test
    @DisplayName("markSuccess: sets SUCCESS and records the returned balance")
    void markSuccess_shouldSetStatusAndBalance() {
        TransactionEntity pending = leg(100L, awa(), TransactionType.DEPOSIT, TransactionStatus.PENDING);
        when(repository.findById(100L)).thenReturn(Optional.of(pending));
        when(repository.save(pending)).thenReturn(pending);

        TransactionEntity result = recorder.markSuccess(100L, new BigDecimal("20000"));

        assertThat(result.getStatus()).isEqualTo(TransactionStatus.SUCCESS);
        assertThat(result.getBalanceAfter()).isEqualByComparingTo("20000");
        verify(repository).save(pending);
    }

    @Test
    @DisplayName("markSuccess: throws IllegalStateException when the row is missing")
    void markSuccess_shouldFailWhenRowMissing() {
        when(repository.findById(100L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> recorder.markSuccess(100L, BigDecimal.ONE))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("markReversed: timestamps the leg as reversed")
    void markReversed_shouldSetReversedAt() {
        TransactionEntity success = leg(100L, awa(), TransactionType.WITHDRAWAL, TransactionStatus.SUCCESS);
        when(repository.findById(100L)).thenReturn(Optional.of(success));

        recorder.markReversed(100L);

        assertThat(success.getReversedAt()).isNotNull();
    }

    @Test
    @DisplayName("discard: deletes the row by ID")
    void discard_shouldDeleteById() {
        recorder.discard(100L);

        ArgumentCaptor<Long> id = ArgumentCaptor.forClass(Long.class);
        verify(repository).deleteById(id.capture());
        assertThat(id.getValue()).isEqualTo(100L);
    }
}

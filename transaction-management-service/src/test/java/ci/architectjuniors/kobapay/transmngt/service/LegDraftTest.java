package ci.architectjuniors.kobapay.transmngt.service;

import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.AMOUNT;
import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.awa;
import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.leg;
import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.moussa;
import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.transferLeg;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionStatus;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Les fabriques de {@link LegDraft} décident du sens et des liens de chaque jambe : on les vérifie une par une. */
@DisplayName("LegDraft")
class LegDraftTest {

    private static final UUID TRANSFER = UUID.randomUUID();
    private static final UUID REVERSAL = UUID.randomUUID();

    @Test
    @DisplayName("regular: copie propriétaire et montant, sans contrepartie ni référence de transfert")
    void regular_shouldCopyOwnerOnly() {
        LegDraft draft = LegDraft.regular(awa(), TransactionType.DEPOSIT, AMOUNT, "Dépôt");

        assertThat(draft.walletId()).isEqualTo(1L);
        assertThat(draft.userId()).isEqualTo(10L);
        assertThat(draft.ownerFirstName()).isEqualTo("Awa");
        assertThat(draft.ownerLastName()).isEqualTo("Kouassi");
        assertThat(draft.type()).isEqualTo(TransactionType.DEPOSIT);
        assertThat(draft.description()).isEqualTo("Dépôt");
        assertThat(draft.counterparty()).isNull();
        assertThat(draft.transferReference()).isNull();
        assertThat(draft.reversalOfTransferReference()).isNull();
    }

    @Test
    @DisplayName("transferLeg: l'autre portefeuille devient la contrepartie et la référence du transfert est posée")
    void transferLeg_shouldDescribeCounterparty() {
        LegDraft draft = LegDraft.transferLeg(awa(), TransactionType.WITHDRAWAL, AMOUNT, moussa(), TRANSFER);

        assertThat(draft.walletId()).isEqualTo(1L);
        assertThat(draft.counterparty().walletId()).isEqualTo(2L);
        assertThat(draft.counterparty().userId()).isEqualTo(20L);
        assertThat(draft.counterparty().firstName()).isEqualTo("Moussa");
        assertThat(draft.counterparty().lastName()).isEqualTo("Traoré");
        assertThat(draft.counterparty().phoneNumber()).isEqualTo("+2250712345678");
        assertThat(draft.transferReference()).isEqualTo(TRANSFER);
        assertThat(draft.reversalOfTransferReference()).isNull();
    }

    @Test
    @DisplayName("reversing: mouvement inverse sur le même portefeuille, même contrepartie, lié à l'annulation")
    void reversing_shouldInvertLegAndKeepCounterparty() {
        TransactionEntity originalDebit = transferLeg(10L, awa(), TransactionType.WITHDRAWAL,
                TransactionStatus.SUCCESS, moussa(), TRANSFER);

        LegDraft draft = LegDraft.reversing(originalDebit, REVERSAL, TRANSFER, "Annulation");

        assertThat(draft.type()).isEqualTo(TransactionType.DEPOSIT);
        assertThat(draft.walletId()).isEqualTo(1L);
        assertThat(draft.userId()).isEqualTo(10L);
        assertThat(draft.amount()).isEqualByComparingTo(AMOUNT);
        assertThat(draft.counterparty().userId()).isEqualTo(20L);
        assertThat(draft.transferReference()).isEqualTo(REVERSAL);
        assertThat(draft.reversalOfTransferReference()).isEqualTo(TRANSFER);
        assertThat(draft.description()).isEqualTo("Annulation");
    }

    @Test
    @DisplayName("reversing: un dépôt d'origine donne un retrait")
    void reversing_shouldTurnDepositIntoWithdrawal() {
        TransactionEntity originalCredit = transferLeg(11L, moussa(), TransactionType.DEPOSIT,
                TransactionStatus.SUCCESS, awa(), TRANSFER);

        assertThat(LegDraft.reversing(originalCredit, REVERSAL, TRANSFER, "x").type())
                .isEqualTo(TransactionType.WITHDRAWAL);
    }

    @Test
    @DisplayName("refunding: mouvement inverse isolé, sans contrepartie ni référence de transfert propre")
    void refunding_shouldDropCounterpartyAndTransferReference() {
        TransactionEntity originalDebit = transferLeg(10L, awa(), TransactionType.WITHDRAWAL,
                TransactionStatus.SUCCESS, moussa(), TRANSFER);

        LegDraft draft = LegDraft.refunding(originalDebit, TRANSFER, "Remboursement");

        assertThat(draft.type()).isEqualTo(TransactionType.DEPOSIT);
        assertThat(draft.walletId()).isEqualTo(1L);
        assertThat(draft.counterparty()).isNull();
        assertThat(draft.transferReference()).isNull();
        assertThat(draft.reversalOfTransferReference()).isEqualTo(TRANSFER);
    }

    @Test
    @DisplayName("Counterparty.of(jambe): null si la jambe n'a pas de contrepartie")
    void counterpartyOfLeg_shouldBeNullWithoutCounterparty() {
        TransactionEntity plain = leg(1L, awa(), TransactionType.DEPOSIT, TransactionStatus.SUCCESS);

        assertThat(LegDraft.Counterparty.of(plain)).isNull();
    }
}

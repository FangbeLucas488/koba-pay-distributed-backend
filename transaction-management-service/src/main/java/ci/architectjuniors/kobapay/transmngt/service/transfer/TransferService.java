package ci.architectjuniors.kobapay.transmngt.service.transfer;

import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionResponse;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransferRequest;

/**
 * Business logic of peer-to-peer transfers between KobaPay users.
 *
 * <p>
 * A transfer is recorded as two linked transactions that share the same
 * transfer reference:
 * a {@code WITHDRAWAL} on the sender's wallet and a {@code DEPOSIT} on the
 * recipient's wallet.
 * Each one points to the wallet on the other side, so both users can see who
 * sent or received the money.
 */
public interface TransferService {

    /**
     * Moves money from the sender's wallet to the wallet of the user owning the
     * given phone number.
     * Saga, not a single DB transaction (the wallets live in another service):
     * both legs are recorded PENDING, debit then credit are applied remotely with
     * idempotent calls, and a failed credit is compensated by refunding the sender.
     *
     * @param senderUserId id of the authenticated user who sends the money
     * @param request      recipient phone number and amount
     * @return the sender-side transaction (type {@code WITHDRAWAL}), including the
     *         recipient as counterparty
     * @throws ci.architectjuniors.kobapay.common.exception.BusinessRuleException        unknown
     *                                                                                      recipient,
     *                                                                                      or
     *                                                                                      transfer
     *                                                                                      to
     *                                                                                      oneself
     * @throws ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException    a
     *                                                                                      wallet
     *                                                                                      is
     *                                                                                      missing
     * @throws ci.architectjuniors.kobapay.common.exception.InsufficientBalanceException the
     *                                                                                      sender's
     *                                                                                      balance
     *                                                                                      is
     *                                                                                      too
     *                                                                                      low
     */
    TransactionResponse transfer(Long senderUserId, TransferRequest request);
}

package ci.architectjuniors.kobapay.transmngt.service.transferReversal;

import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionResponse;
import ci.architectjuniors.kobapay.transmngt.service.transfer.TransferService;

import java.util.UUID;


/**
 * Back-office use case: cancel a transfer that was sent to the wrong person.
 * Sending a transfer lives in {@link TransferService}; this service only reverses one.
 */
public interface TransferReversalService {

    /**
     * Takes the money back from the recipient and refunds the sender.
     * <p>
     * Allowed only if the transfer is the sender's last transaction, has not been reversed
     * yet, and the recipient still has enough balance.
     *
     * @param transferReference reference shared by the two legs of the transfer to cancel
     * @return the refund transaction seen by the sender
     */
    TransactionResponse reverse(UUID transferReference);
}
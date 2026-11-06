package ci.architectjuniors.kobapay.transmngt.service.user;

import java.math.BigDecimal;
import java.util.UUID;

import ci.architectjuniors.kobapay.transmngt.model.dto.WalletView;

/**
 * The only access point from this service to user-wallet-service.
 * User and wallet data are not stored in this service's database. Reads act on behalf of the
 * calling user; {@link #credit} and {@link #debit} are authenticated as this service, for that
 * single operation.
 */
public interface UserWalletClient {

    /** @throws ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException if the wallet is unknown (404) */
    WalletView getWallet(Long walletId);

    /** @throws ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException if the user has no wallet (404) */
    WalletView getWalletByUserId(Long userId);

    /**
     * Accepts the phone number as entered; user-wallet-service normalizes it.
     *
     * @throws ci.architectjuniors.kobapay.common.exception.BusinessRuleException if no KobaPay account matches the number (remote 404)
     */
    WalletView getWalletByPhoneNumber(String phoneNumber);

    /**
     * Credits the wallet and returns its new balance. The {@code reference} is an idempotency key,
     * so replaying the same call does not credit the wallet twice.
     *
     * @throws ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException if the wallet is unknown (404)
     * @throws ci.architectjuniors.kobapay.transmngt.exception.UserWalletUnavailableException if the service is unreachable and the outcome is unknown
     */
    BigDecimal credit(Long walletId, BigDecimal amount, UUID reference);

    /**
     * Debits the wallet and returns its new balance, using the same idempotency contract as {@link #credit}.
     *
     * @throws ci.architectjuniors.kobapay.common.exception.InsufficientBalanceException if the balance is insufficient (422)
     */
    BigDecimal debit(Long walletId, BigDecimal amount, UUID reference);
}

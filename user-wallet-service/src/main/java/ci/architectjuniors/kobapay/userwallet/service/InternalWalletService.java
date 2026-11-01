package ci.architectjuniors.kobapay.userwallet.service;

import java.math.BigDecimal;
import java.util.UUID;

import ci.architectjuniors.kobapay.userwallet.model.dto.InternalWalletResponse;

/**
 * Operations reserved for other services through {@code /internal/**}. The transaction-management
 * service uses this API to read wallets and update balances.
 */
public interface InternalWalletService {

    /** @throws ci.architectjuniors.kobapay.userwallet.exception.ResourceNotFoundException unknown wallet */
    InternalWalletResponse getById(Long id);

    /** @throws ci.architectjuniors.kobapay.userwallet.exception.ResourceNotFoundException no wallet found for this user */
    InternalWalletResponse getByUserId(Long userId);

    /**
     * Accepts Ivorian phone numbers in local and international formats.
     *
     * @throws ci.architectjuniors.kobapay.userwallet.exception.ResourceNotFoundException no wallet found for this phone number
     */
    InternalWalletResponse getByPhoneNumber(String phoneNumber);

    /**
     * Credits the wallet. Replaying the same {@code reference} returns the original result without
     * changing the balance.
     *
     * @return the wallet with its balance immediately after this movement
     * @throws ci.architectjuniors.kobapay.userwallet.exception.ResourceNotFoundException unknown wallet
     * @throws ci.architectjuniors.kobapay.userwallet.exception.BusinessRuleException     reference already used for a different operation
     */
    InternalWalletResponse credit(Long id, BigDecimal amount, UUID reference);

    /**
     * Debits the wallet with the same idempotency contract as {@link #credit}.
     *
     * @throws ci.architectjuniors.kobapay.userwallet.exception.InsufficientBalanceException insufficient balance
     */
    InternalWalletResponse debit(Long id, BigDecimal amount, UUID reference);
}

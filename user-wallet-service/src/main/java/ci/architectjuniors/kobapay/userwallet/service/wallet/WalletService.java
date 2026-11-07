package ci.architectjuniors.kobapay.userwallet.service.wallet;

import ci.architectjuniors.kobapay.common.dto.PageResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.wallet.WalletBalanceResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.wallet.WalletResponse;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Wallet business logic. Wallet creation is automatic (when the user is created), and wallet
 * deletion follows user deletion. Transactions are owned by transaction-management-service,
 * which calls the credit/debit endpoints of WalletController (service scopes) to move the balance.
 */
public interface WalletService {

    /**
     * @throws ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException unknown wallet
     */
    WalletResponse getById(Long id);

    /**
     * @throws ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException no wallet found for this user
     */
    WalletResponse getByUserId(Long userId);

    /**
     * @throws ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException no wallet found for this phone number
     */
    WalletResponse getByPhoneNumber(String phoneNumber);

    /**
     * Returns a paginated list of wallets.
     */
    PageResponse<WalletResponse> findAll(Pageable pageable);

    /**
     * @throws ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException unknown wallet
     */
    WalletBalanceResponse getBalance(Long id);

    /**
     * Credits the wallet. Replaying the same {@code reference} returns the original result without
     * changing the balance.
     *
     * @return the wallet with its balance immediately after this movement
     * @throws ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException unknown wallet
     * @throws ci.architectjuniors.kobapay.common.exception.BusinessRuleException     reference already used for a different operation
     */
    WalletResponse credit(Long id, BigDecimal amount, UUID reference);

    /**
     * Debits the wallet with the same idempotency contract as {@link #credit}.
     *
     * @throws ci.architectjuniors.kobapay.common.exception.InsufficientBalanceException insufficient balance
     */
    WalletResponse debit(Long id, BigDecimal amount, UUID reference);
}

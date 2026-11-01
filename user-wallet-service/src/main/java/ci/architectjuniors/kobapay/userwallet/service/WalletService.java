package ci.architectjuniors.kobapay.userwallet.service;

import java.math.BigDecimal;

import org.springframework.data.domain.Pageable;

import ci.architectjuniors.kobapay.userwallet.model.dto.PageResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.WalletBalanceResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.WalletResponse;

/**
 * Wallet business logic. Wallet creation is automatic (when the user is created),
 * and wallet deletion follows user deletion. Transactions are owned by
 * transaction-management-service, which calls credit/debit to move the balance.
 */
public interface WalletService {

    /** @throws ci.architectjuniors.kobapay.userwallet.exception.ResourceNotFoundException unknown wallet */
    WalletResponse getById(Long id);

    /** @throws ci.architectjuniors.kobapay.userwallet.exception.ResourceNotFoundException no wallet found for this user */
    WalletResponse getByUserId(Long userId);

    /** @throws ci.architectjuniors.kobapay.userwallet.exception.ResourceNotFoundException no wallet found for this phone number */
    WalletResponse getByPhoneNumber(String phoneNumber);

    /** Returns a paginated list of wallets. */
    PageResponse<WalletResponse> findAll(Pageable pageable);

    /** @throws ci.architectjuniors.kobapay.userwallet.exception.ResourceNotFoundException unknown wallet */
    WalletBalanceResponse getBalance(Long id);

    /**
     * Credits the wallet and returns the new balance.
     *
     * @throws ci.architectjuniors.kobapay.userwallet.exception.ResourceNotFoundException unknown wallet
     */
    WalletBalanceResponse credit(Long id, BigDecimal amount);

    /**
     * Debits the wallet and returns the new balance.
     *
     * @throws ci.architectjuniors.kobapay.userwallet.exception.ResourceNotFoundException unknown wallet
     * @throws ci.architectjuniors.kobapay.userwallet.exception.InsufficientBalanceException insufficient balance
     */
    WalletBalanceResponse debit(Long id, BigDecimal amount);
}
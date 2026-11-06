package ci.architectjuniors.kobapay.transmngt.service.transaction;

import java.util.UUID;

import ci.architectjuniors.kobapay.transmngt.model.dto.MyTransactionRequest;
import ci.architectjuniors.kobapay.common.dto.PageResponse;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionCreateRequest;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionResponse;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionUpdateRequest;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;
import org.springframework.data.domain.Pageable;

/**
 * Transaction business logic. This is the ONLY entry point for modifying
 * a wallet balance (deposit / withdrawal).
 */
public interface TransactionService {

    /**
     * Creates a transaction and applies it on the wallet held by user-wallet-service.
     * The call is idempotent on the transaction reference; it is not a single DB transaction.
     *
     * @throws ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException      unknown wallet
     * @throws ci.architectjuniors.kobapay.common.exception.InsufficientBalanceException   withdrawal exceeding the balance
     */
    TransactionResponse create(TransactionCreateRequest request);

    /**
     * Same as {@link #create} but on the wallet owned by the given user (self-service deposit / withdrawal).
     *
     * @throws ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException      user without wallet
     * @throws ci.architectjuniors.kobapay.common.exception.InsufficientBalanceException   withdrawal exceeding the balance
     */
    TransactionResponse createForUser(Long userId, MyTransactionRequest request);

    /** @throws ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException unknown transaction */
    TransactionResponse getById(Long id);

    /** @throws ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException unknown reference */
    TransactionResponse getByReference(UUID reference);

    /** Searches transactions by optional owner details and type. */
    PageResponse<TransactionResponse> findAll(String search, TransactionType type, Pageable pageable);

    /**
     * Wallet transaction history, from newest to oldest.
     *
     * @throws ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException unknown wallet
     */
    PageResponse<TransactionResponse> findByWallet(Long walletId, Pageable pageable);

    /** History of a user (all their wallets' transactions), from newest to oldest. */
    PageResponse<TransactionResponse> findByUser(Long userId, Pageable pageable);

    /**
     * Updates the description only: the amount, type, and balance are immutable.
     *
     * @throws ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException unknown transaction
     */
    TransactionResponse updateDescription(Long id, TransactionUpdateRequest request);

    /**
     * Deletes an unsuccessful transaction (PENDING or FAILED).
     *
     * @throws ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException unknown transaction
     * @throws ci.architectjuniors.kobapay.common.exception.BusinessRuleException     SUCCESS transaction (immutable)
     */
    void delete(Long id);
}
package ci.architectjuniors.kobapay.transmngt.service.transaction;

import java.util.Locale;
import java.util.UUID;

import ci.architectjuniors.kobapay.common.exception.BusinessRuleException;
import ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException;
import ci.architectjuniors.kobapay.transmngt.model.dto.MyTransactionRequest;
import ci.architectjuniors.kobapay.common.dto.PageResponse;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionCreateRequest;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionResponse;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionUpdateRequest;
import ci.architectjuniors.kobapay.transmngt.model.dto.WalletView;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionStatus;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;
import ci.architectjuniors.kobapay.transmngt.model.mapper.TransactionMapper;
import ci.architectjuniors.kobapay.transmngt.repository.TransactionRepository;
import ci.architectjuniors.kobapay.transmngt.service.LegDraft;
import ci.architectjuniors.kobapay.transmngt.service.user.UserWalletClient;
import ci.architectjuniors.kobapay.transmngt.service.WalletMovementExecutor;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TransactionServiceImpl implements TransactionService {

    private static final String RESOURCE = "Transaction";

    private final TransactionRepository transactionRepository;
    private final UserWalletClient userWalletClient;
    private final TransactionRecorder recorder;
    private final WalletMovementExecutor executor;
    private final TransactionMapper mapper;

    /** No JPA transaction is held open while calling the remote wallet service. */
    @Override
    public TransactionResponse create(TransactionCreateRequest request) {
        WalletView wallet = userWalletClient.getWallet(request.walletId());
        TransactionEntity pending = recorder.open(
                LegDraft.regular(wallet, request.type(), request.amount(), request.description()));
        return mapper.toResponse(executor.execute(pending));
    }

    /** Same flow as {@link #create}; the wallet is resolved from the authenticated user, never from the request. */
    @Override
    public TransactionResponse createForUser(Long userId, MyTransactionRequest request) {
        WalletView wallet = userWalletClient.getWalletByUserId(userId);
        TransactionEntity pending = recorder.open(
                LegDraft.regular(wallet, request.type(), request.amount(), request.description()));
        return mapper.toResponse(executor.execute(pending));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<TransactionResponse> findByWallet(Long walletId, Pageable pageable) {
        userWalletClient.getWallet(walletId); // Validate that the wallet exists before reading its history.
        return PageResponse.from(
                transactionRepository.findByWalletIdOrderByCreatedAtDesc(walletId, pageable).map(mapper::toResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<TransactionResponse> findByUser(Long userId, Pageable pageable) {
        return PageResponse.from(
                transactionRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable).map(mapper::toResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public TransactionResponse getById(Long id) {
        return mapper.toResponse(findOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public TransactionResponse getByReference(UUID reference) {
        return transactionRepository.findByReference(reference)
                .map(mapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE + " (référence)", reference));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<TransactionResponse> findAll(String search, TransactionType type, Pageable pageable) {
        String s = search == null ? "" : search.trim();
        String term = s.isEmpty() ? "" : "%" + s.toLowerCase(Locale.ROOT) + "%";
        return PageResponse.from(transactionRepository.search(type, term, pageable).map(mapper::toResponse));
    }

    @Override
    @Transactional
    public TransactionResponse updateDescription(Long id, TransactionUpdateRequest request) {
        TransactionEntity transaction = findOrThrow(id);
        transaction.setDescription(request.description());
        return mapper.toResponse(transaction);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        TransactionEntity transaction = findOrThrow(id);
        if (transaction.getStatus() == TransactionStatus.SUCCESS) {
            throw new BusinessRuleException(
                    "Une transaction aboutie (SUCCESS) est immuable et ne peut pas être supprimée");
        }
        transactionRepository.delete(transaction);
    }

    private TransactionEntity findOrThrow(Long id) {
        return transactionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }
}
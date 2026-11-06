package ci.architectjuniors.kobapay.userwallet.service.wallet;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ci.architectjuniors.kobapay.common.dto.PageResponse;
import ci.architectjuniors.kobapay.common.exception.BusinessRuleException;
import ci.architectjuniors.kobapay.common.exception.InsufficientBalanceException;
import ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException;
import ci.architectjuniors.kobapay.userwallet.utils.Identifiers;
import ci.architectjuniors.kobapay.userwallet.model.dto.wallet.WalletBalanceResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.wallet.WalletResponse;
import ci.architectjuniors.kobapay.userwallet.model.entity.WalletEntity;
import ci.architectjuniors.kobapay.userwallet.model.entity.WalletMovementEntity;
import ci.architectjuniors.kobapay.userwallet.model.entity.WalletMovementType;
import ci.architectjuniors.kobapay.userwallet.model.mapper.WalletMapper;
import ci.architectjuniors.kobapay.userwallet.repository.WalletMovementRepository;
import ci.architectjuniors.kobapay.userwallet.repository.WalletRepository;
import lombok.RequiredArgsConstructor;

/** Implements wallet lookup and idempotent balance movements. */
@Service
@RequiredArgsConstructor
public class WalletServiceImpl implements WalletService {

    private static final String RESOURCE = "Portefeuille";
    private static final String REFERENCE_REUSED = "La référence %s a déjà été utilisée pour une autre opération";

    private final WalletRepository walletRepository;
    private final WalletMovementRepository movementRepository;
    private final WalletMapper mapper;

    @Override
    @Transactional(readOnly = true)
    public WalletResponse getById(Long id) {
        return mapper.toResponse(findOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public WalletBalanceResponse getBalance(Long id) {
        return mapper.toBalance(findOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public WalletResponse getByUserId(Long userId) {
        return walletRepository.findByUserId(userId)
                .map(mapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE + " de l'utilisateur", userId));
    }

    @Override
    @Transactional(readOnly = true)
    public WalletResponse getByPhoneNumber(String phoneNumber) {
        String phone = Identifiers.normalizePhone(phoneNumber);
        return walletRepository.findByUserPhoneNumber(phone)
                .map(mapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE + " du numéro", phone));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<WalletResponse> findAll(Pageable pageable) {
        return PageResponse.from(walletRepository.findAll(pageable).map(mapper::toResponse));
    }

    @Override
    @Transactional
    public WalletResponse credit(Long id, BigDecimal amount, UUID reference) {
        return applyMovement(id, amount, reference, WalletMovementType.CREDIT);
    }

    @Override
    @Transactional
    public WalletResponse debit(Long id, BigDecimal amount, UUID reference) {
        return applyMovement(id, amount, reference, WalletMovementType.DEBIT);
    }

    /**
     * Locks the wallet before checking the movement log so concurrent requests with the same
     * reference are serialized and the later request replays the first result.
     */
    private WalletResponse applyMovement(Long id, BigDecimal amount, UUID reference, WalletMovementType type) {
        WalletEntity wallet = lockOrThrow(id);

        Optional<WalletMovementEntity> alreadyApplied = movementRepository.findByReference(reference);
        if (alreadyApplied.isPresent()) {
            return replay(wallet, alreadyApplied.get(), amount, type);
        }

        BigDecimal newBalance = switch (type) {
            case CREDIT -> wallet.getBalance().add(amount);
            case DEBIT -> {
                if (wallet.getBalance().compareTo(amount) < 0) {
                    throw new InsufficientBalanceException(wallet.getBalance(), amount);
                }
                yield wallet.getBalance().subtract(amount);
            }
        };
        wallet.setBalance(newBalance);
        movementRepository.save(new WalletMovementEntity(reference, id, type, amount, newBalance));
        return mapper.toResponse(walletRepository.saveAndFlush(wallet));
    }

    /** Returns the balance recorded by the first matching operation without changing the wallet. */
    private WalletResponse replay(WalletEntity wallet, WalletMovementEntity previous, BigDecimal amount,
            WalletMovementType type) {
        boolean sameOperation = previous.getWalletId().equals(wallet.getId())
                && previous.getType() == type
                && previous.getAmount().compareTo(amount) == 0;
        if (!sameOperation) {
            throw new BusinessRuleException(REFERENCE_REUSED.formatted(previous.getReference()));
        }
        WalletResponse current = mapper.toResponse(wallet);
        return new WalletResponse(current.id(), current.userId(), previous.getBalanceAfter(), current.currency(),
                current.createdAt(), current.ownerFirstName(), current.ownerLastName(), current.ownerPhoneNumber());
    }

    private WalletEntity lockOrThrow(Long id) {
        return walletRepository.findAllByIdInForUpdate(List.of(id)).stream()
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }

    private WalletEntity findOrThrow(Long id) {
        return walletRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }
}

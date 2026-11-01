package ci.architectjuniors.kobapay.userwallet.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.architectjuniors.kobapay.userwallet.configuration.Identifiers;
import ci.architectjuniors.kobapay.userwallet.exception.BusinessRuleException;
import ci.architectjuniors.kobapay.userwallet.exception.InsufficientBalanceException;
import ci.architectjuniors.kobapay.userwallet.exception.ResourceNotFoundException;
import ci.architectjuniors.kobapay.userwallet.model.dto.InternalWalletResponse;
import ci.architectjuniors.kobapay.userwallet.model.entity.WalletEntity;
import ci.architectjuniors.kobapay.userwallet.model.entity.WalletMovementEntity;
import ci.architectjuniors.kobapay.userwallet.model.entity.WalletMovementType;
import ci.architectjuniors.kobapay.userwallet.model.mapper.WalletMapper;
import ci.architectjuniors.kobapay.userwallet.repository.WalletMovementRepository;
import ci.architectjuniors.kobapay.userwallet.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implements wallet operations used by trusted internal services. */
@Service
@RequiredArgsConstructor
public class InternalWalletServiceImpl implements InternalWalletService {

    private static final String RESOURCE = "Portefeuille";
    private static final String REFERENCE_REUSED = "La référence %s a déjà été utilisée pour une autre opération";

    private final WalletRepository walletRepository;
    private final WalletMovementRepository movementRepository;
    private final WalletMapper mapper;

    @Override
    @Transactional(readOnly = true)
    public InternalWalletResponse getById(Long id) {
        return walletRepository.findById(id)
                .map(mapper::toInternal)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }

    @Override
    @Transactional(readOnly = true)
    public InternalWalletResponse getByUserId(Long userId) {
        return walletRepository.findByUserId(userId)
                .map(mapper::toInternal)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE + " de l'utilisateur", userId));
    }

    @Override
    @Transactional(readOnly = true)
    public InternalWalletResponse getByPhoneNumber(String phoneNumber) {
        String phone = Identifiers.normalizePhone(phoneNumber);
        return walletRepository.findByUserPhoneNumber(phone)
                .map(mapper::toInternal)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE + " du numéro", phone));
    }

    @Override
    @Transactional
    public InternalWalletResponse credit(Long id, BigDecimal amount, UUID reference) {
        return applyMovement(id, amount, reference, WalletMovementType.CREDIT);
    }

    @Override
    @Transactional
    public InternalWalletResponse debit(Long id, BigDecimal amount, UUID reference) {
        return applyMovement(id, amount, reference, WalletMovementType.DEBIT);
    }

    /**
     * Locks the wallet before checking the movement log so concurrent requests with the same
     * reference are serialized and the later request replays the first result.
     */
    private InternalWalletResponse applyMovement(Long id, BigDecimal amount, UUID reference,
            WalletMovementType type) {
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
        return mapper.toInternal(walletRepository.saveAndFlush(wallet));
    }

    /** Returns the balance recorded by the first matching operation without changing the wallet. */
    private InternalWalletResponse replay(WalletEntity wallet, WalletMovementEntity previous, BigDecimal amount,
            WalletMovementType type) {
        boolean sameOperation = previous.getWalletId().equals(wallet.getId())
                && previous.getType() == type
                && previous.getAmount().compareTo(amount) == 0;
        if (!sameOperation) {
            throw new BusinessRuleException(REFERENCE_REUSED.formatted(previous.getReference()));
        }
        InternalWalletResponse current = mapper.toInternal(wallet);
        return new InternalWalletResponse(current.id(), current.userId(), previous.getBalanceAfter(),
                current.ownerFirstName(), current.ownerLastName(), current.ownerPhoneNumber());
    }

    private WalletEntity lockOrThrow(Long id) {
        return walletRepository.findAllByIdInForUpdate(List.of(id)).stream()
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }
}

package ci.architectjuniors.kobapay.userwallet.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ci.architectjuniors.kobapay.userwallet.configuration.Identifiers;
import ci.architectjuniors.kobapay.userwallet.exception.InsufficientBalanceException;
import ci.architectjuniors.kobapay.userwallet.exception.ResourceNotFoundException;
import ci.architectjuniors.kobapay.userwallet.model.dto.PageResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.WalletBalanceResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.WalletResponse;
import ci.architectjuniors.kobapay.userwallet.model.entity.WalletEntity;
import ci.architectjuniors.kobapay.userwallet.model.mapper.WalletMapper;
import ci.architectjuniors.kobapay.userwallet.repository.WalletRepository;
import lombok.RequiredArgsConstructor;

/** Implements wallet lookup and balance movement operations. */
@Service
@RequiredArgsConstructor
public class WalletServiceImpl implements WalletService {

    private static final String RESOURCE = "Portefeuille";

    private final WalletRepository walletRepository;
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
    public WalletBalanceResponse credit(Long id, BigDecimal amount) {
        WalletEntity wallet = lockOrThrow(id);
        wallet.setBalance(wallet.getBalance().add(amount));
        return mapper.toBalance(walletRepository.saveAndFlush(wallet));
    }

    @Override
    @Transactional
    public WalletBalanceResponse debit(Long id, BigDecimal amount) {
        WalletEntity wallet = lockOrThrow(id);
        if (wallet.getBalance().compareTo(amount) < 0) {
            throw new InsufficientBalanceException(wallet.getBalance(), amount);
        }
        wallet.setBalance(wallet.getBalance().subtract(amount));
        return mapper.toBalance(walletRepository.saveAndFlush(wallet));
    }

    private WalletEntity lockOrThrow(Long id) {
        return walletRepository.findAllByIdInForUpdate(List.of(id)).stream()
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }

    // Read-only lookups used by getById and getBalance.
    private WalletEntity findOrThrow(Long id) {
        return walletRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }
}
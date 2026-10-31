package ci.architectjuniors.kobapay.userwallet.wallet.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import ci.architectjuniors.kobapay.userwallet.service.WalletServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import ci.architectjuniors.kobapay.userwallet.configuration.Identifiers;
import ci.architectjuniors.kobapay.userwallet.exception.InsufficientBalanceException;
import ci.architectjuniors.kobapay.userwallet.exception.ResourceNotFoundException;
import ci.architectjuniors.kobapay.userwallet.model.dto.PageResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.WalletBalanceResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.WalletResponse;
import ci.architectjuniors.kobapay.userwallet.model.entity.UserEntity;
import ci.architectjuniors.kobapay.userwallet.model.entity.WalletEntity;
import ci.architectjuniors.kobapay.userwallet.model.mapper.WalletMapper;
import ci.architectjuniors.kobapay.userwallet.repository.WalletRepository;

/**
 * Unit tests for {@link WalletServiceImpl}.
 *
 * The service reads wallets and moves their balance (credit/debit). It is called
 * by transaction-management-service, which owns the transactions. The repository
 * is a mock, so no database is needed.
 *
 * Run this class only:
 * {@code ./mvnw test -Dtest=WalletServiceImplTest}
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("WalletServiceImpl")
class WalletServiceImplTest {

    private static final String PHONE = "0707070707";

    @Mock
    private WalletRepository walletRepository;

    private WalletServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new WalletServiceImpl(walletRepository, Mappers.getMapper(WalletMapper.class));
    }

    // Helper: wallet id=1, owned by user id=5, balance 2500 XOF
    private WalletEntity wallet() {
        UserEntity user = new UserEntity();
        user.setId(5L);

        WalletEntity wallet = new WalletEntity();
        wallet.setId(1L);
        wallet.setUser(user);
        wallet.setBalance(new BigDecimal("2500"));
        wallet.setCreatedAt(Instant.now());
        return wallet;
    }

    // ==================================================================
    // READING A WALLET
    // ==================================================================

    @Test
    @DisplayName("getById: returns the wallet (owner, balance, XOF currency)")
    void getById_shouldReturnWallet() {
        when(walletRepository.findById(1L)).thenReturn(Optional.of(wallet()));

        WalletResponse response = service.getById(1L);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.userId()).isEqualTo(5L);
        assertThat(response.balance()).isEqualByComparingTo("2500");
        assertThat(response.currency()).isEqualTo("XOF");
    }

    @Test
    @DisplayName("getById: throws ResourceNotFoundException if the wallet does not exist")
    void getById_shouldThrowWhenUnknown() {
        when(walletRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    @DisplayName("getByUserId: finds the wallet from the user's id")
    void getByUserId_shouldReturnWallet() {
        when(walletRepository.findByUserId(5L)).thenReturn(Optional.of(wallet()));

        WalletResponse response = service.getByUserId(5L);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.userId()).isEqualTo(5L);
    }

    @Test
    @DisplayName("getByUserId: throws ResourceNotFoundException if the user has no wallet")
    void getByUserId_shouldThrowWhenNoWallet() {
        when(walletRepository.findByUserId(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getByUserId(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("getByPhoneNumber: finds the wallet from the owner's phone number")
    void getByPhoneNumber_shouldReturnWallet() {
        when(walletRepository.findByUserPhoneNumber(Identifiers.normalizePhone(PHONE)))
                .thenReturn(Optional.of(wallet()));

        WalletResponse response = service.getByPhoneNumber(PHONE);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.userId()).isEqualTo(5L);
    }

    @Test
    @DisplayName("getByPhoneNumber: throws ResourceNotFoundException if no wallet matches")
    void getByPhoneNumber_shouldThrowWhenUnknown() {
        when(walletRepository.findByUserPhoneNumber(Identifiers.normalizePhone(PHONE)))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getByPhoneNumber(PHONE))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("findAll: converts the page of entities into a page of DTOs")
    void findAll_shouldMapPage() {
        Pageable pageable = PageRequest.of(0, 10);
        when(walletRepository.findAll(pageable))
                .thenReturn(new PageImpl<>(List.of(wallet()), pageable, 1));

        PageResponse<WalletResponse> page = service.findAll(pageable);

        assertThat(page.content()).hasSize(1);
        assertThat(page.content().get(0).id()).isEqualTo(1L);
        assertThat(page.totalElements()).isEqualTo(1);
    }

    // ==================================================================
    // CHECKING THE BALANCE
    // ==================================================================

    @Test
    @DisplayName("getBalance: returns the current balance and currency")
    void getBalance_shouldReturnCurrentBalance() {
        when(walletRepository.findById(1L)).thenReturn(Optional.of(wallet()));

        WalletBalanceResponse balance = service.getBalance(1L);

        assertThat(balance.walletId()).isEqualTo(1L);
        assertThat(balance.balance()).isEqualByComparingTo("2500");
        assertThat(balance.currency()).isEqualTo("XOF");
    }

    @Test
    @DisplayName("getBalance: throws ResourceNotFoundException if the wallet does not exist")
    void getBalance_shouldThrowWhenUnknown() {
        when(walletRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getBalance(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ==================================================================
    // CREDIT
    // ==================================================================

    @Test
    @DisplayName("credit: adds the amount to the balance and saves the wallet")
    void credit_shouldIncreaseBalance() {
        WalletEntity wallet = wallet();
        when(walletRepository.findAllByIdInForUpdate(List.of(1L))).thenReturn(List.of(wallet));
        when(walletRepository.saveAndFlush(any(WalletEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        WalletBalanceResponse response = service.credit(1L, new BigDecimal("1000"));

        ArgumentCaptor<WalletEntity> captor = ArgumentCaptor.forClass(WalletEntity.class);
        verify(walletRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getBalance()).isEqualByComparingTo("3500");
        assertThat(response.walletId()).isEqualTo(1L);
        assertThat(response.balance()).isEqualByComparingTo("3500");
    }

    @Test
    @DisplayName("credit: throws ResourceNotFoundException if the wallet does not exist")
    void credit_shouldThrowWhenUnknown() {
        when(walletRepository.findAllByIdInForUpdate(List.of(99L))).thenReturn(List.of());

        assertThatThrownBy(() -> service.credit(99L, new BigDecimal("1000")))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(walletRepository, never()).saveAndFlush(any(WalletEntity.class));
    }

    // ==================================================================
    // DEBIT
    // ==================================================================

    @Test
    @DisplayName("debit: subtracts the amount from the balance and saves the wallet")
    void debit_shouldDecreaseBalance() {
        WalletEntity wallet = wallet();
        when(walletRepository.findAllByIdInForUpdate(List.of(1L))).thenReturn(List.of(wallet));
        when(walletRepository.saveAndFlush(any(WalletEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        WalletBalanceResponse response = service.debit(1L, new BigDecimal("1000"));

        assertThat(wallet.getBalance()).isEqualByComparingTo("1500");
        assertThat(response.balance()).isEqualByComparingTo("1500");
    }

    @Test
    @DisplayName("debit: allows emptying the wallet (amount equal to the balance)")
    void debit_shouldAllowEmptyingWallet() {
        WalletEntity wallet = wallet();
        when(walletRepository.findAllByIdInForUpdate(List.of(1L))).thenReturn(List.of(wallet));
        when(walletRepository.saveAndFlush(any(WalletEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        WalletBalanceResponse response = service.debit(1L, new BigDecimal("2500"));

        assertThat(response.balance()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("debit: throws InsufficientBalanceException and leaves the balance untouched")
    void debit_shouldThrowWhenBalanceIsInsufficient() {
        WalletEntity wallet = wallet();
        when(walletRepository.findAllByIdInForUpdate(List.of(1L))).thenReturn(List.of(wallet));

        assertThatThrownBy(() -> service.debit(1L, new BigDecimal("3000")))
                .isInstanceOf(InsufficientBalanceException.class)
                .hasMessageContaining("Solde insuffisant");

        assertThat(wallet.getBalance()).isEqualByComparingTo("2500");
        verify(walletRepository, never()).saveAndFlush(any(WalletEntity.class));
    }

    @Test
    @DisplayName("debit: throws ResourceNotFoundException if the wallet does not exist")
    void debit_shouldThrowWhenUnknown() {
        when(walletRepository.findAllByIdInForUpdate(List.of(99L))).thenReturn(List.of());

        assertThatThrownBy(() -> service.debit(99L, new BigDecimal("500")))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(walletRepository, never()).saveAndFlush(any(WalletEntity.class));
    }
}
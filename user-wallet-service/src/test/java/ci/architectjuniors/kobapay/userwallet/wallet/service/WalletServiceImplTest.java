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
import java.util.UUID;

import ci.architectjuniors.kobapay.userwallet.service.wallet.WalletServiceImpl;
import ci.architectjuniors.kobapay.common.exception.BusinessRuleException;
import ci.architectjuniors.kobapay.userwallet.model.entity.WalletMovementEntity;
import ci.architectjuniors.kobapay.userwallet.model.entity.WalletMovementType;
import ci.architectjuniors.kobapay.userwallet.repository.WalletMovementRepository;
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

import ci.architectjuniors.kobapay.userwallet.utils.Identifiers;
import ci.architectjuniors.kobapay.common.exception.InsufficientBalanceException;
import ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException;
import ci.architectjuniors.kobapay.common.dto.PageResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.wallet.WalletBalanceResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.wallet.WalletResponse;
import ci.architectjuniors.kobapay.userwallet.model.entity.UserEntity;
import ci.architectjuniors.kobapay.userwallet.model.entity.WalletEntity;
import ci.architectjuniors.kobapay.userwallet.model.mapper.WalletMapper;
import ci.architectjuniors.kobapay.userwallet.repository.WalletRepository;

/**
 * Unit tests for {@link WalletServiceImpl}.
 *
 * The service reads wallets and moves their balance with idempotent credit/debit,
 * called through the protected wallet API by transaction-management-service.
 * The repositories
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
    @Mock
    private WalletMovementRepository movementRepository;

    private WalletServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new WalletServiceImpl(walletRepository, movementRepository, Mappers.getMapper(WalletMapper.class));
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
    // CREDIT / DEBIT (idempotent)
    // ==================================================================

    private static final UUID REFERENCE = UUID.fromString("11111111-1111-1111-1111-111111111111");

    @Test
    @DisplayName("credit: adds the amount, records the movement and returns the new balance")
    void credit_shouldIncreaseBalanceAndRecordMovement() {
        WalletEntity wallet = wallet();
        when(walletRepository.findAllByIdInForUpdate(List.of(1L))).thenReturn(List.of(wallet));
        when(movementRepository.findByReference(REFERENCE)).thenReturn(Optional.empty());
        when(walletRepository.saveAndFlush(any(WalletEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        WalletResponse response = service.credit(1L, new BigDecimal("1000"), REFERENCE);

        assertThat(response.balance()).isEqualByComparingTo("3500");
        ArgumentCaptor<WalletMovementEntity> movement = ArgumentCaptor.forClass(WalletMovementEntity.class);
        verify(movementRepository).save(movement.capture());
        assertThat(movement.getValue().getReference()).isEqualTo(REFERENCE);
        assertThat(movement.getValue().getBalanceAfter()).isEqualByComparingTo("3500");
    }

    @Test
    @DisplayName("credit: replaying the same reference returns the first result and changes nothing")
    void credit_shouldReplayWithoutChangingBalance() {
        WalletEntity wallet = wallet();
        wallet.setBalance(new BigDecimal("9999")); // balance has moved on since the first call
        when(walletRepository.findAllByIdInForUpdate(List.of(1L))).thenReturn(List.of(wallet));
        when(movementRepository.findByReference(REFERENCE)).thenReturn(Optional.of(
                new WalletMovementEntity(REFERENCE, 1L, WalletMovementType.CREDIT, new BigDecimal("1000"),
                        new BigDecimal("3500"))));

        WalletResponse response = service.credit(1L, new BigDecimal("1000"), REFERENCE);

        assertThat(response.balance()).isEqualByComparingTo("3500");
        assertThat(wallet.getBalance()).isEqualByComparingTo("9999");
        verify(walletRepository, never()).saveAndFlush(any(WalletEntity.class));
    }

    @Test
    @DisplayName("credit: a reference already used for another operation is refused")
    void credit_shouldRejectReusedReference() {
        when(walletRepository.findAllByIdInForUpdate(List.of(1L))).thenReturn(List.of(wallet()));
        when(movementRepository.findByReference(REFERENCE)).thenReturn(Optional.of(
                new WalletMovementEntity(REFERENCE, 1L, WalletMovementType.DEBIT, new BigDecimal("1000"),
                        new BigDecimal("1500"))));

        assertThatThrownBy(() -> service.credit(1L, new BigDecimal("1000"), REFERENCE))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    @DisplayName("credit: throws ResourceNotFoundException if the wallet does not exist")
    void credit_shouldThrowWhenUnknown() {
        when(walletRepository.findAllByIdInForUpdate(List.of(99L))).thenReturn(List.of());

        assertThatThrownBy(() -> service.credit(99L, new BigDecimal("1000"), REFERENCE))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(walletRepository, never()).saveAndFlush(any(WalletEntity.class));
    }

    @Test
    @DisplayName("debit: subtracts the amount and returns the new balance")
    void debit_shouldDecreaseBalance() {
        WalletEntity wallet = wallet();
        when(walletRepository.findAllByIdInForUpdate(List.of(1L))).thenReturn(List.of(wallet));
        when(movementRepository.findByReference(REFERENCE)).thenReturn(Optional.empty());
        when(walletRepository.saveAndFlush(any(WalletEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        WalletResponse response = service.debit(1L, new BigDecimal("1000"), REFERENCE);

        assertThat(wallet.getBalance()).isEqualByComparingTo("1500");
        assertThat(response.balance()).isEqualByComparingTo("1500");
    }

    @Test
    @DisplayName("debit: throws InsufficientBalanceException and leaves the balance untouched")
    void debit_shouldThrowWhenBalanceIsInsufficient() {
        WalletEntity wallet = wallet();
        when(walletRepository.findAllByIdInForUpdate(List.of(1L))).thenReturn(List.of(wallet));
        when(movementRepository.findByReference(REFERENCE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.debit(1L, new BigDecimal("3000"), REFERENCE))
                .isInstanceOf(InsufficientBalanceException.class)
                .hasMessageContaining("Solde insuffisant");

        assertThat(wallet.getBalance()).isEqualByComparingTo("2500");
        verify(walletRepository, never()).saveAndFlush(any(WalletEntity.class));
        verify(movementRepository, never()).save(any(WalletMovementEntity.class));
    }
}

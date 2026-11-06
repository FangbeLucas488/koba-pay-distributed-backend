package ci.architectjuniors.kobapay.transmngt.service;

import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.AMOUNT;
import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.awa;
import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.leg;
import static ci.architectjuniors.kobapay.transmngt.service.ServiceTestData.response;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.architectjuniors.kobapay.common.exception.BusinessRuleException;
import ci.architectjuniors.kobapay.common.exception.InsufficientBalanceException;
import ci.architectjuniors.kobapay.common.exception.ResourceNotFoundException;
import ci.architectjuniors.kobapay.transmngt.exception.UserWalletUnavailableException;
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
import ci.architectjuniors.kobapay.transmngt.service.transaction.TransactionRecorder;
import ci.architectjuniors.kobapay.transmngt.service.transaction.TransactionServiceImpl;
import ci.architectjuniors.kobapay.transmngt.service.user.UserWalletClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/**
 * Tests {@link TransactionServiceImpl} orchestration: wallet lookup, PENDING leg creation, and
 * remote execution. Collaborators are mocked, so no database or network calls are made.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("TransactionServiceImpl")
class TransactionServiceImplTest {

    @Mock
    private TransactionRepository transactionRepository;
    @Mock
    private UserWalletClient userWalletClient;
    @Mock
    private TransactionRecorder recorder;
    @Mock
    private WalletMovementExecutor executor;
    @Mock
    private TransactionMapper mapper;

    private TransactionServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new TransactionServiceImpl(transactionRepository, userWalletClient, recorder, executor, mapper);
    }

    // ------------------------------------------------------------------ create

    @Test
    @DisplayName("create: loads the wallet, opens and executes a leg, then returns the finalized leg")
    void create_shouldOpenThenExecute() {
        WalletView wallet = awa();
        TransactionEntity pending = leg(100L, wallet, TransactionType.DEPOSIT, TransactionStatus.PENDING);
        TransactionEntity done = leg(100L, wallet, TransactionType.DEPOSIT, TransactionStatus.SUCCESS);
        TransactionResponse expected = response(100L);
        when(userWalletClient.getWallet(1L)).thenReturn(wallet);
        when(recorder.open(any(LegDraft.class))).thenReturn(pending);
        when(executor.execute(pending)).thenReturn(done);
        when(mapper.toResponse(done)).thenReturn(expected);

        TransactionResponse result = service.create(
                new TransactionCreateRequest(1L, TransactionType.DEPOSIT, AMOUNT, "Dépôt Orange Money"));

        assertThat(result).isSameAs(expected);
        ArgumentCaptor<LegDraft> draft = ArgumentCaptor.forClass(LegDraft.class);
        verify(recorder).open(draft.capture());
        assertThat(draft.getValue().walletId()).isEqualTo(1L);
        assertThat(draft.getValue().userId()).isEqualTo(10L);
        assertThat(draft.getValue().ownerLastName()).isEqualTo("Kouassi");
        assertThat(draft.getValue().type()).isEqualTo(TransactionType.DEPOSIT);
        assertThat(draft.getValue().amount()).isEqualByComparingTo(AMOUNT);
        assertThat(draft.getValue().description()).isEqualTo("Dépôt Orange Money");
        assertThat(draft.getValue().counterparty()).isNull();
        assertThat(draft.getValue().transferReference()).isNull();
    }

    @Test
    @DisplayName("create: passes a withdrawal with the WITHDRAWAL type")
    void create_shouldPassWithdrawalType() {
        WalletView wallet = awa();
        TransactionEntity pending = leg(100L, wallet, TransactionType.WITHDRAWAL, TransactionStatus.PENDING);
        when(userWalletClient.getWallet(1L)).thenReturn(wallet);
        when(recorder.open(any(LegDraft.class))).thenReturn(pending);
        when(executor.execute(pending)).thenReturn(pending);
        when(mapper.toResponse(pending)).thenReturn(response(100L));

        service.create(new TransactionCreateRequest(1L, TransactionType.WITHDRAWAL, AMOUNT, null));

        ArgumentCaptor<LegDraft> draft = ArgumentCaptor.forClass(LegDraft.class);
        verify(recorder).open(draft.capture());
        assertThat(draft.getValue().type()).isEqualTo(TransactionType.WITHDRAWAL);
        assertThat(draft.getValue().description()).isNull();
    }

    @Test
    @DisplayName("create: an unknown wallet is not recorded or executed")
    void create_shouldStopWhenWalletUnknown() {
        when(userWalletClient.getWallet(9L)).thenThrow(new ResourceNotFoundException("Portefeuille", 9L));

        assertThatThrownBy(() -> service.create(new TransactionCreateRequest(9L, TransactionType.DEPOSIT, AMOUNT, null)))
                .isInstanceOf(ResourceNotFoundException.class);

        verifyNoInteractions(recorder, executor);
    }

    @Test
    @DisplayName("create: propagates executor refusals such as insufficient balance")
    void create_shouldPropagateRefusal() {
        TransactionEntity pending = leg(100L, awa(), TransactionType.WITHDRAWAL, TransactionStatus.PENDING);
        when(userWalletClient.getWallet(1L)).thenReturn(awa());
        when(recorder.open(any(LegDraft.class))).thenReturn(pending);
        when(executor.execute(pending)).thenThrow(new InsufficientBalanceException("Solde insuffisant"));

        assertThatThrownBy(() -> service.create(new TransactionCreateRequest(1L, TransactionType.WITHDRAWAL, AMOUNT, null)))
                .isInstanceOf(InsufficientBalanceException.class);
        verify(mapper, never()).toResponse(any());
    }

    @Test
    @DisplayName("create: propagates user-wallet-service unavailability and keeps the leg PENDING")
    void create_shouldPropagateUnavailability() {
        TransactionEntity pending = leg(100L, awa(), TransactionType.DEPOSIT, TransactionStatus.PENDING);
        when(userWalletClient.getWallet(1L)).thenReturn(awa());
        when(recorder.open(any(LegDraft.class))).thenReturn(pending);
        when(executor.execute(pending)).thenThrow(new UserWalletUnavailableException(null));

        assertThatThrownBy(() -> service.create(new TransactionCreateRequest(1L, TransactionType.DEPOSIT, AMOUNT, null)))
                .isInstanceOf(UserWalletUnavailableException.class);
        verify(recorder, never()).discard(any());
    }

    // ------------------------------------------------------------------ lectures

    @Test
    @DisplayName("findByWallet: verifies the wallet exists and returns the mapped page")
    void findByWallet_shouldCheckWalletAndMapPage() {
        Pageable pageable = PageRequest.of(0, 20);
        TransactionEntity entity = leg(100L, awa(), TransactionType.DEPOSIT, TransactionStatus.SUCCESS);
        TransactionResponse dto = response(100L);
        when(userWalletClient.getWallet(1L)).thenReturn(awa());
        when(transactionRepository.findByWalletIdOrderByCreatedAtDesc(1L, pageable))
                .thenReturn(new PageImpl<>(List.of(entity), pageable, 1));
        when(mapper.toResponse(entity)).thenReturn(dto);

        PageResponse<TransactionResponse> page = service.findByWallet(1L, pageable);

        assertThat(page.content()).containsExactly(dto);
        assertThat(page.totalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("findByWallet: does not read history for an unknown wallet")
    void findByWallet_shouldFailWhenWalletUnknown() {
        when(userWalletClient.getWallet(9L)).thenThrow(new ResourceNotFoundException("Portefeuille", 9L));

        assertThatThrownBy(() -> service.findByWallet(9L, PageRequest.of(0, 20)))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(transactionRepository);
    }

    @Test
    @DisplayName("findByUser: reads local history without calling user-wallet-service")
    void findByUser_shouldReadLocalHistoryOnly() {
        Pageable pageable = PageRequest.of(1, 5);
        TransactionEntity entity = leg(100L, awa(), TransactionType.DEPOSIT, TransactionStatus.SUCCESS);
        when(transactionRepository.findByUserIdOrderByCreatedAtDesc(10L, pageable))
                .thenReturn(new PageImpl<>(List.of(entity), pageable, 6));
        when(mapper.toResponse(entity)).thenReturn(response(100L));

        PageResponse<TransactionResponse> page = service.findByUser(10L, pageable);

        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(5);
        assertThat(page.totalElements()).isEqualTo(6);
        verifyNoInteractions(userWalletClient);
    }

    @Test
    @DisplayName("getById: returns the transaction or throws ResourceNotFoundException")
    void getById_shouldReturnOrThrow() {
        TransactionEntity entity = leg(100L, awa(), TransactionType.DEPOSIT, TransactionStatus.SUCCESS);
        TransactionResponse dto = response(100L);
        when(transactionRepository.findById(100L)).thenReturn(Optional.of(entity));
        when(transactionRepository.findById(99L)).thenReturn(Optional.empty());
        when(mapper.toResponse(entity)).thenReturn(dto);

        assertThat(service.getById(100L)).isSameAs(dto);
        assertThatThrownBy(() -> service.getById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Transaction introuvable (id=99)");
    }

    @Test
    @DisplayName("getByReference: returns the transaction or throws ResourceNotFoundException")
    void getByReference_shouldReturnOrThrow() {
        UUID known = UUID.randomUUID();
        UUID unknown = UUID.randomUUID();
        TransactionEntity entity = leg(100L, awa(), TransactionType.DEPOSIT, TransactionStatus.SUCCESS);
        TransactionResponse dto = response(100L);
        when(transactionRepository.findByReference(known)).thenReturn(Optional.of(entity));
        when(transactionRepository.findByReference(unknown)).thenReturn(Optional.empty());
        when(mapper.toResponse(entity)).thenReturn(dto);

        assertThat(service.getByReference(known)).isSameAs(dto);
        assertThatThrownBy(() -> service.getByReference(unknown)).isInstanceOf(ResourceNotFoundException.class);
    }

    // ------------------------------------------------------------------ findAll

    @Test
    @DisplayName("findAll: trims and lowercases the search term, wraps it in percent signs, and passes the type filter")
    void findAll_shouldBuildLikeTerm() {
        Pageable pageable = PageRequest.of(0, 20);
        when(transactionRepository.search(any(), any(), any())).thenReturn(new PageImpl<>(List.of(), pageable, 0));

        service.findAll("  AwA  ", TransactionType.DEPOSIT, pageable);

        verify(transactionRepository).search(TransactionType.DEPOSIT, "%awa%", pageable);
    }

    @Test
    @DisplayName("findAll: passes an empty search term when the search is absent or blank")
    void findAll_shouldPassEmptyTermWhenNoSearch() {
        Pageable pageable = PageRequest.of(0, 20);
        when(transactionRepository.search(any(), any(), any())).thenReturn(new PageImpl<>(List.of(), pageable, 0));

        service.findAll(null, null, pageable);
        service.findAll("   ", null, pageable);

        verify(transactionRepository, org.mockito.Mockito.times(2)).search(null, "", pageable);
    }

    // ------------------------------------------------------------------ updateDescription / delete

    @Test
    @DisplayName("updateDescription: changes only the description")
    void updateDescription_shouldChangeDescriptionOnly() {
        TransactionEntity entity = leg(100L, awa(), TransactionType.DEPOSIT, TransactionStatus.SUCCESS);
        entity.setDescription("avant");
        when(transactionRepository.findById(100L)).thenReturn(Optional.of(entity));
        when(mapper.toResponse(entity)).thenReturn(response(100L));

        service.updateDescription(100L, new TransactionUpdateRequest("après"));

        assertThat(entity.getDescription()).isEqualTo("après");
        assertThat(entity.getAmount()).isEqualByComparingTo(AMOUNT);
        assertThat(entity.getStatus()).isEqualTo(TransactionStatus.SUCCESS);
    }

    @Test
    @DisplayName("updateDescription: throws ResourceNotFoundException for an unknown transaction")
    void updateDescription_shouldThrowWhenUnknown() {
        when(transactionRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateDescription(99L, new TransactionUpdateRequest("x")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("delete: removes a PENDING or FAILED transaction")
    void delete_shouldRemoveUnsuccessfulTransactions() {
        TransactionEntity pending = leg(100L, awa(), TransactionType.DEPOSIT, TransactionStatus.PENDING);
        TransactionEntity failed = leg(101L, awa(), TransactionType.DEPOSIT, TransactionStatus.FAILED);
        when(transactionRepository.findById(100L)).thenReturn(Optional.of(pending));
        when(transactionRepository.findById(101L)).thenReturn(Optional.of(failed));

        service.delete(100L);
        service.delete(101L);

        verify(transactionRepository).delete(pending);
        verify(transactionRepository).delete(failed);
    }

    @Test
    @DisplayName("delete: a SUCCESS transaction is immutable and throws BusinessRuleException")
    void delete_shouldRefuseSuccess() {
        TransactionEntity success = leg(100L, awa(), TransactionType.DEPOSIT, TransactionStatus.SUCCESS);
        when(transactionRepository.findById(100L)).thenReturn(Optional.of(success));

        assertThatThrownBy(() -> service.delete(100L)).isInstanceOf(BusinessRuleException.class);
        verify(transactionRepository, never()).delete(any(TransactionEntity.class));
    }

    @Test
    @DisplayName("delete: throws ResourceNotFoundException for an unknown transaction")
    void delete_shouldThrowWhenUnknown() {
        when(transactionRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(99L)).isInstanceOf(ResourceNotFoundException.class);
    }
}

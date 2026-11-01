package ci.architectjuniors.kobapay.transmngt.model.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Each row represents one movement on one wallet. A transfer creates two rows (a sender withdrawal
 * and a recipient deposit) that share the same {@code transferReference}.
 *
 * <p>
 * There are no JPA relationships to users or wallets because they belong to user-wallet-service.
 * Their IDs and a snapshot of their names are stored at the time of the operation, allowing history,
 * name search, and counterparty display without a remote call.
 */
@Entity
@Table(name = "transactions", indexes = {
        @Index(name = "idx_transactions_wallet_created", columnList = "wallet_id, created_at DESC"),
        @Index(name = "idx_transactions_user_created", columnList = "user_id, created_at DESC"),
        @Index(name = "idx_transactions_transfer_reference", columnList = "transfer_reference")
}, uniqueConstraints = {
        // Database guard: a transfer can have only one reversal leg per transaction type.
        @UniqueConstraint(name = "uk_transactions_reversal_leg", columnNames = { "reversal_of_transfer_reference", "type" })
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TransactionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Public reference and idempotency key for user-wallet-service calls, generated when the object
     * is created and reused for every retry of the same row.
     */
    @Column(nullable = false, unique = true, updatable = false)
    private UUID reference = UUID.randomUUID();

    // Store IDs only; wallets and users belong to user-wallet-service.
    @Column(name = "wallet_id", nullable = false)
    private Long walletId;

    // Wallet owner copied at creation to filter the user's transactions and find their latest
    // transaction without calling the other service.
    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(name = "owner_first_name", nullable = false, updatable = false, length = 100)
    private String ownerFirstName;

    @Column(name = "owner_last_name", nullable = false, updatable = false, length = 100)
    private String ownerLastName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionStatus status = TransactionStatus.SUCCESS;

    @Column(nullable = false, precision = 19, scale = 0)
    private BigDecimal amount;

    /** Remains empty while PENDING because the balance is known only after user-wallet-service responds. */
    @Column(name = "balance_after", precision = 19, scale = 0)
    private BigDecimal balanceAfter;

    @Column(length = 255)
    private String description;

    /** Set on both transfer legs after reversal; null otherwise. */
    @Column(name = "reversed_at")
    private Instant reversedAt;

    /** Set only on reversal legs; identifies the transfer being reversed. */
    @Column(name = "reversal_of_transfer_reference")
    private UUID reversalOfTransferReference;

    // ---- Transfer counterparty snapshot. All fields are null for standalone deposits or withdrawals.

    @Column(name = "counterparty_wallet_id")
    private Long counterpartyWalletId;

    @Column(name = "counterparty_user_id")
    private Long counterpartyUserId;

    @Column(name = "counterparty_first_name", length = 100)
    private String counterpartyFirstName;

    @Column(name = "counterparty_last_name", length = 100)
    private String counterpartyLastName;

    @Column(name = "counterparty_phone_number", length = 14)
    private String counterpartyPhoneNumber;

    /** Shared by both legs of a transfer; null for a standalone deposit or withdrawal. */
    @Column(name = "transfer_reference")
    private UUID transferReference;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }
}

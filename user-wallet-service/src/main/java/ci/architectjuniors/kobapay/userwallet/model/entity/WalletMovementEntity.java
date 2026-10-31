package ci.architectjuniors.kobapay.userwallet.model.entity;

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
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Journal des mouvements de solde demandés par transaction-management-service.
 *
 * <p>
 * La {@code reference} est la clé d'idempotence : si l'appelant rejoue le même
 * appel (timeout, nouvelle tentative), le solde n'est pas modifié une seconde
 * fois et le solde obtenu lors du premier appel est renvoyé.
 */
@Entity
@Table(name = "wallet_movements", indexes = {
        @Index(name = "idx_wallet_movements_wallet", columnList = "wallet_id")
})
@Getter
@NoArgsConstructor
public class WalletMovementEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private UUID reference;

    // Id simple : le journal ne sert qu'à rejouer une réponse, pas à naviguer
    @Column(name = "wallet_id", nullable = false, updatable = false)
    private Long walletId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, updatable = false)
    private WalletMovementType type;

    @Column(nullable = false, precision = 19, scale = 0, updatable = false)
    private BigDecimal amount;

    @Column(name = "balance_after", nullable = false, precision = 19, scale = 0, updatable = false)
    private BigDecimal balanceAfter;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public WalletMovementEntity(UUID reference, Long walletId, WalletMovementType type, BigDecimal amount,
            BigDecimal balanceAfter) {
        this.reference = reference;
        this.walletId = walletId;
        this.type = type;
        this.amount = amount;
        this.balanceAfter = balanceAfter;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }
}

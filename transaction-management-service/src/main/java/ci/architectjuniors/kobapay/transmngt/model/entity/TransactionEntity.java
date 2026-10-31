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
 * Une ligne = un mouvement sur UN portefeuille. Un transfert en produit deux (retrait chez
 * l'expéditeur, dépôt chez le destinataire) qui partagent la même {@code transferReference}.
 *
 * <p>
 * Aucune relation JPA vers les utilisateurs ou les portefeuilles : ils vivent dans la base de
 * user-wallet-service. On garde leurs identifiants, plus une COPIE (instantané) des noms au
 * moment de l'opération. Ainsi l'historique, la recherche par nom et l'affichage de la
 * contrepartie fonctionnent sans appel distant, même si user-wallet-service est arrêté.
 */
@Entity
@Table(name = "transactions", indexes = {
        @Index(name = "idx_transactions_wallet_created", columnList = "wallet_id, created_at DESC"),
        @Index(name = "idx_transactions_user_created", columnList = "user_id, created_at DESC"),
        @Index(name = "idx_transactions_transfer_reference", columnList = "transfer_reference")
}, uniqueConstraints = {
        // Garde-fou en base : un transfert ne peut avoir qu'une seule annulation (une jambe par type)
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
     * Référence publique ET clé d'idempotence des appels à user-wallet-service : générée dès la
     * création de l'objet, donc identique à chaque nouvelle tentative de la même ligne.
     */
    @Column(nullable = false, unique = true, updatable = false)
    private UUID reference = UUID.randomUUID();

    // Ids simples : wallets et users vivent dans la base de user-wallet-service
    @Column(name = "wallet_id", nullable = false)
    private Long walletId;

    // Propriétaire du portefeuille, copié à la création. Permet de filtrer "mes transactions"
    // et de retrouver la dernière transaction d'un utilisateur sans appeler l'autre service.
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

    /** Vide tant que la transaction est PENDING : le solde n'est connu qu'après la réponse de user-wallet-service. */
    @Column(name = "balance_after", precision = 19, scale = 0)
    private BigDecimal balanceAfter;

    @Column(length = 255)
    private String description;

    /** Renseigné sur les deux jambes d'un transfert une fois annulé. Null sinon. */
    @Column(name = "reversed_at")
    private Instant reversedAt;

    /** Renseigné uniquement sur les jambes créées par une annulation : référence du transfert annulé. */
    @Column(name = "reversal_of_transfer_reference")
    private UUID reversalOfTransferReference;

    // ---- Autre partie d'un transfert (instantané). Tout est null pour un dépôt/retrait simple.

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

    /** Partagée par les deux jambes d'un transfert. Null pour un dépôt/retrait simple. */
    @Column(name = "transfer_reference")
    private UUID transferReference;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }
}

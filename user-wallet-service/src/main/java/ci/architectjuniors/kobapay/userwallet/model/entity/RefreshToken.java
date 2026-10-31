package ci.architectjuniors.kobapay.userwallet.model.entity;

import java.time.Instant;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A refresh token issued to a user.
 * The raw value is NEVER stored, only its SHA-256 hash:
 * if the database leaks, the stolen tokens are unusable.
 */
@Entity
@Table(name = "refresh_tokens", indexes = @Index(name = "idx_refresh_family", columnList = "familyId"))
@Getter
@Setter
@NoArgsConstructor
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** SHA-256 hash (hex) of the raw token sent to the client. */
    @Column(nullable = false, unique = true, length = 64)
    private String tokenHash;

    private Long userId;

    /**
     * "Session" identifier. All tokens issued from the same login
     * share
     * the same family: this lets us revoke everything at once if a token is stolen.
     */
    @Column(nullable = false, length = 36)
    private String familyId;

    @Column(nullable = false)
    private Instant expiresAt;

    /** True once the token has been consumed (rotation) or revoked (logout). */
    @Column(nullable = false)
    private boolean revoked;

    @Column(nullable = false)
    private Instant createdAt;
}
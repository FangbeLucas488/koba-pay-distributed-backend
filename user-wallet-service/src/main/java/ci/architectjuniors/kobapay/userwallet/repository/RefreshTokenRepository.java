package ci.architectjuniors.kobapay.userwallet.repository;

import java.time.Instant;
import java.util.Optional;

import ci.architectjuniors.kobapay.userwallet.model.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;


public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /**
     * Revokes all the tokens of a session (used on logout and when a theft is
     * detected).
     */
    @Modifying
    @Query("update RefreshToken t set t.revoked = true where t.familyId = :familyId and t.revoked = false")
    int revokeFamily(@Param("familyId") String familyId);

    /**
     * Cleanup: deletes expired tokens (call it from a @Scheduled method if you
     * want).
     */
    @Modifying
    @Query("delete from RefreshToken t where t.expiresAt < :now")
    int deleteExpired(@Param("now") Instant now);
}
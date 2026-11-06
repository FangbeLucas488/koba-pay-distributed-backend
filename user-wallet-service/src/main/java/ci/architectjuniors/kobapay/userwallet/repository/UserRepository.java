package ci.architectjuniors.kobapay.userwallet.repository;

import java.util.Optional;

import ci.architectjuniors.kobapay.common.security.Role;
import ci.architectjuniors.kobapay.userwallet.model.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface UserRepository extends JpaRepository<UserEntity, Long> {
    boolean existsByPhoneNumber(String phoneNumber);

    boolean existsByEmail(String email);

    boolean existsByPhoneNumberAndIdNot(String phoneNumber, Long id);

    boolean existsByEmailAndIdNot(String email, Long id);

    Optional<UserEntity> findByEmail(String email);

    Optional<UserEntity> findByPhoneNumber(String phoneNumber);

    @Query("""
            SELECT u FROM UserEntity u
            WHERE (:role IS NULL OR u.role = :role)
              AND (:term = ''
                   OR LOWER(CONCAT(u.lastName, ' ', u.firstName)) LIKE :term
                   OR LOWER(CONCAT(u.firstName, ' ', u.lastName)) LIKE :term
                   OR LOWER(u.email) LIKE :term
                   OR u.phoneNumber LIKE :phone)
            """)
    Page<UserEntity> search(@Param("role") Role role,
            @Param("term") String term,
            @Param("phone") String phone,
            Pageable pageable);
}
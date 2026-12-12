
package com.creatorforge.credits;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface CreditWalletRepository extends JpaRepository<CreditWallet, UUID> {

    Optional<CreditWallet> findByUserId(UUID userId);

    Optional<CreditWallet> findByUserEmail(String email);

    @Query(value = """
            SELECT cw.*
            FROM credit_wallets cw
            JOIN users u ON u.id = cw.user_id
            WHERE u.email = :email
            FOR UPDATE
            """, nativeQuery = true)
    Optional<CreditWallet> findByUserEmailForUpdate(@Param("email") String email);
}

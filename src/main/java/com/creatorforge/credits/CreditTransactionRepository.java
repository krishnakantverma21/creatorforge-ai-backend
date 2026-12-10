
package com.creatorforge.credits;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface CreditTransactionRepository
        extends JpaRepository<CreditTransaction, UUID> {

    List<CreditTransaction>
    findAllByWallet_User_EmailOrderByCreatedAtDesc(String email);
}


package com.creatorforge.credits;

import java.time.Instant;
import java.util.UUID;

public record CreditTransactionResponse(
        UUID id,
        long amount,
        String transactionType,
        String description,
        String referenceId,
        Instant createdAt
) {

    public static CreditTransactionResponse from(
            CreditTransaction transaction
    ) {
        return new CreditTransactionResponse(
                transaction.getId(),
                transaction.getAmount(),
                transaction.getTransactionType(),
                transaction.getDescription(),
                transaction.getReferenceId(),
                transaction.getCreatedAt()
        );
    }
}

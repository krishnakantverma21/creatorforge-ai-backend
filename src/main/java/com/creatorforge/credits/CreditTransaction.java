
package com.creatorforge.credits;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "credit_transactions")
public class CreditTransaction {

    @Id
    @Column(columnDefinition = "BINARY(16)")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "wallet_id", nullable = false)
    private CreditWallet wallet;

    @Column(nullable = false)
    private long amount;

    @Column(name = "transaction_type", nullable = false, length = 24)
    private String transactionType;

    @Column(nullable = false)
    private String description;

    @Column(name = "reference_id", length = 100)
    private String referenceId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected CreditTransaction() {
    }

    public CreditTransaction(
            CreditWallet wallet,
            long amount,
            String type,
            String description
    ) {
        this.id = UUID.randomUUID();
        this.wallet = wallet;
        this.amount = amount;
        this.transactionType = type;
        this.description = description;
        this.createdAt = Instant.now();
    }

    // Getters

    public UUID getId() {
        return id;
    }

    public CreditWallet getWallet() {
        return wallet;
    }

    public long getAmount() {
        return amount;
    }

    public String getTransactionType() {
        return transactionType;
    }

    public String getDescription() {
        return description;
    }

    public String getReferenceId() {
        return referenceId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

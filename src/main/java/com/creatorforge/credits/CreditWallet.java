package com.creatorforge.credits;

import com.creatorforge.user.User;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="credit_wallets")
public class CreditWallet {
 @Id @Column(columnDefinition="BINARY(16)") private UUID id;
 @OneToOne(fetch=FetchType.LAZY) @JoinColumn(name="user_id", nullable=false, unique=true) private User user;
 @Column(nullable=false) private long balance;
 @Version private long version;
 @Column(name="created_at",nullable=false,updatable=false) private Instant createdAt;
 @Column(name="updated_at",nullable=false) private Instant updatedAt;
 protected CreditWallet(){}
 public CreditWallet(User user,long balance){this.id=UUID.randomUUID();this.user=user;this.balance=balance;this.createdAt=Instant.now();this.updatedAt=this.createdAt;}
 public UUID getId(){return id;} public long getBalance(){return balance;} public User getUser(){return user;}
 public void debit(long amount){if(amount<=0)throw new IllegalArgumentException("Debit amount must be positive");if(balance<amount)throw new IllegalStateException("Insufficient credits");balance-=amount;updatedAt=Instant.now();}
 public void credit(long amount){if(amount<=0)throw new IllegalArgumentException("Credit amount must be positive");balance=Math.addExact(balance,amount);updatedAt=Instant.now();}
}

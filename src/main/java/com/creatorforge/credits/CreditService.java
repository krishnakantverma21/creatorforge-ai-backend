
package com.creatorforge.credits;

import com.creatorforge.notification.NotificationService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CreditService {

    private static final Logger logger =
            LoggerFactory.getLogger(CreditService.class);

    private final CreditWalletRepository wallets;
    private final CreditTransactionRepository transactions;
    private final NotificationService notificationService;

    public CreditService(
            CreditWalletRepository wallets,
            CreditTransactionRepository transactions,
            NotificationService notificationService
    ) {
        this.wallets = wallets;
        this.transactions = transactions;
        this.notificationService = notificationService;
    }

    // =====================================
    // CREDIT DEDUCTION
    // =====================================

    @Transactional
    public void debit(
            String email,
            long amount,
            String description
    ) {

        if (amount <= 0) {
            throw new IllegalArgumentException(
                    "Credit debit must be positive"
            );
        }

        CreditWallet wallet = wallets.findByUserEmailForUpdate(email)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Credit wallet not found"
                        )
                );

        if (wallet.getBalance() < amount) {
            throw new ResponseStatusException(
                    HttpStatus.PAYMENT_REQUIRED,
                    "Not enough credits. Please add credits to continue."
            );
        }

        wallet.debit(amount);

        transactions.save(
                new CreditTransaction(
                        wallet,
                        -amount,
                        "DEBIT",
                        description
                )
        );

        // Create credit deduction notification
        try {

            notificationService.createNotification(
                    email,
                    "Credits deducted",
                    amount + " credits have been used. "
                            + "Reason: " + description,
                    "CREDIT_DEBIT"
            );

        } catch (RuntimeException ex) {

            logger.error(
                    "Unable to create credit deduction notification for user: {}",
                    email,
                    ex
            );

        }
    }

    // =====================================
    // CREDIT REFUND
    // =====================================

    @Transactional
    public void refund(
            String email,
            long amount,
            String description
    ) {

        if (amount <= 0) {
            return;
        }

        CreditWallet wallet = wallets.findByUserEmailForUpdate(email)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Credit wallet not found"
                        )
                );

        wallet.credit(amount);

        transactions.save(
                new CreditTransaction(
                        wallet,
                        amount,
                        "REFUND",
                        description
                )
        );

        // Create credit refund notification
        try {

            notificationService.createNotification(
                    email,
                    "Credits refunded",
                    amount + " credits have been refunded. "
                            + "Reason: " + description,
                    "CREDIT_REFUND"
            );

        } catch (RuntimeException ex) {

            logger.error(
                    "Unable to create credit refund notification for user: {}",
                    email,
                    ex
            );

        }
    }

    // =====================================
    // GET CREDIT BALANCE
    // =====================================

    @Transactional(readOnly = true)
    public long balance(String email) {

        return wallets.findByUserEmail(email)
                .map(CreditWallet::getBalance)
                .orElse(0L);
    }
}


package com.creatorforge.credits;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/credits")
public class CreditController {

    private final CreditTransactionRepository transactions;

    public CreditController(
            CreditTransactionRepository transactions
    ) {
        this.transactions = transactions;
    }

    @GetMapping("/transactions")
    public List<CreditTransactionResponse> getTransactions(
            Authentication authentication
    ) {

        String email = authentication.getName();

        return transactions
                .findAllByWallet_User_EmailOrderByCreatedAtDesc(email)
                .stream()
                .map(CreditTransactionResponse::from)
                .toList();
    }
}

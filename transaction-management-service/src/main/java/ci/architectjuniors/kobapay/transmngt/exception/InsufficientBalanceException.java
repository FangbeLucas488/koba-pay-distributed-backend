package ci.architectjuniors.kobapay.transmngt.exception;

import java.math.BigDecimal;

public class InsufficientBalanceException extends RuntimeException {

    public InsufficientBalanceException(BigDecimal balance, BigDecimal amount) {
        super("Solde insuffisant : solde actuel %s XOF, montant demandé %s XOF".formatted(balance, amount));
    }

    /** Message déjà rédigé par user-wallet-service (le solde y est connu, pas ici). */
    public InsufficientBalanceException(String message) {
        super(message);
    }
}

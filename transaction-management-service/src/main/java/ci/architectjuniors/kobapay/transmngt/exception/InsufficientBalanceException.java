package ci.architectjuniors.kobapay.transmngt.exception;

import java.math.BigDecimal;

public class InsufficientBalanceException extends RuntimeException {

    public InsufficientBalanceException(BigDecimal balance, BigDecimal amount) {
        super("Solde insuffisant : solde actuel %s XOF, montant demandé %s XOF".formatted(balance, amount));
    }

    /** Uses the message from user-wallet-service, which has access to the balance. */
    public InsufficientBalanceException(String message) {
        super(message);
    }
}

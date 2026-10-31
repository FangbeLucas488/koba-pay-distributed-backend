package ci.architectjuniors.kobapay.userwallet.exception;

import java.math.BigDecimal;

public class InsufficientBalanceException extends RuntimeException {
    public InsufficientBalanceException(BigDecimal balance, BigDecimal amount) {
        super("Solde insuffisant : solde actuel %s XOF, montant demandé %s XOF".formatted(balance, amount));
    }
}

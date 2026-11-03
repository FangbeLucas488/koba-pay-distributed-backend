package ci.architectjuniors.kobapay.userwallet.model.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * The single operation another service is allowed to perform, rebuilt from the claims of its JWT.
 * It is the authenticated principal of an internal request and is compared with the real request.
 *
 * @param operation {@code credit} or {@code debit}
 * @param tokenId   the {@code jti} claim, useful to correlate logs
 */
public record ServiceCall(String operation, Long walletId, BigDecimal amount, UUID reference, String tokenId) {
}

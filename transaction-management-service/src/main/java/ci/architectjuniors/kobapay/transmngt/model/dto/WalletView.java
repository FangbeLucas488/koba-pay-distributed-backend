package ci.architectjuniors.kobapay.transmngt.model.dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Wallet data returned by user-wallet-service ({@code WalletResponse}).
 * Owner details are stored with the transaction for history, name search, and counterparty display,
 * avoiding later remote calls.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record WalletView(
        Long id,
        Long userId,
        BigDecimal balance,
        String ownerFirstName,
        String ownerLastName,
        String ownerPhoneNumber) {
}

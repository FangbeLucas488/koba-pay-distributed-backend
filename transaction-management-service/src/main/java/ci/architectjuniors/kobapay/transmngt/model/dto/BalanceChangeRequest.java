package ci.architectjuniors.kobapay.transmngt.model.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record BalanceChangeRequest(BigDecimal amount, UUID reference) {}
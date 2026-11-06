package ci.architectjuniors.kobapay.transmngt.model.mapper;

import ci.architectjuniors.kobapay.common.mapper.MapStructConfig;

import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionCounterparty;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionResponse;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * Maps an entity to a response using only transaction columns. Owner and counterparty snapshots are
 * stored during the operation, so no data is read from user-wallet-service.
 */
@Mapper(config = MapStructConfig.class)
public interface TransactionMapper {

    @Mapping(target = "counterparty", expression = "java(toCounterparty(transaction))")
    @Mapping(target = "ownerName",
            expression = "java(transaction.getOwnerLastName() + \" \" + transaction.getOwnerFirstName())")
    TransactionResponse toResponse(TransactionEntity transaction);

    /**
     * Exposes only the counterparty's identity, never their email or balance.
     * Returns null for a standalone deposit or withdrawal.
     */
    default TransactionCounterparty toCounterparty(TransactionEntity transaction) {
        if (transaction.getCounterpartyUserId() == null) {
            return null;
        }
        return new TransactionCounterparty(
                transaction.getCounterpartyUserId(),
                transaction.getCounterpartyLastName(),
                transaction.getCounterpartyFirstName(),
                transaction.getCounterpartyPhoneNumber());
    }
}

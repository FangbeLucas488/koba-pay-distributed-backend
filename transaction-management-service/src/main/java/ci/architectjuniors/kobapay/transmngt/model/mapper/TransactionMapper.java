package ci.architectjuniors.kobapay.transmngt.model.mapper;

import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionCounterparty;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionResponse;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * Entité -> réponse, uniquement à partir des colonnes de la transaction : le propriétaire et la
 * contrepartie sont des copies enregistrées à l'opération, rien n'est lu chez user-wallet-service.
 */
@Mapper(config = MapStructConfig.class)
public interface TransactionMapper {

    @Mapping(target = "counterparty", expression = "java(toCounterparty(transaction))")
    @Mapping(target = "ownerName",
            expression = "java(transaction.getOwnerLastName() + \" \" + transaction.getOwnerFirstName())")
    TransactionResponse toResponse(TransactionEntity transaction);

    /**
     * N'expose que l'identité de l'autre partie, jamais son email ni son solde.
     * Reste null pour un dépôt ou un retrait simple.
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

package ci.architectjuniors.kobapay.userwallet.model.mapper;

import ci.architectjuniors.kobapay.userwallet.model.dto.InternalWalletResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.WalletBalanceResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.WalletResponse;
import ci.architectjuniors.kobapay.userwallet.model.entity.WalletEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;


@Mapper(config = MapStructConfig.class)
public interface WalletMapper {

    @Mapping(target = "userId", source = "user.id")
    WalletResponse toResponse(WalletEntity wallet);

    @Mapping(target = "walletId", source = "id")
    WalletBalanceResponse toBalance(WalletEntity wallet);

    /** Maps the internal wallet view, including the owner's minimal identity. */
    @Mapping(target = "userId", source = "user.id")
    @Mapping(target = "ownerFirstName", source = "user.firstName")
    @Mapping(target = "ownerLastName", source = "user.lastName")
    @Mapping(target = "ownerPhoneNumber", source = "user.phoneNumber")
    InternalWalletResponse toInternal(WalletEntity wallet);
}

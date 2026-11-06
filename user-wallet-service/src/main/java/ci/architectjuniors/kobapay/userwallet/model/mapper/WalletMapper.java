package ci.architectjuniors.kobapay.userwallet.model.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import ci.architectjuniors.kobapay.common.mapper.MapStructConfig;
import ci.architectjuniors.kobapay.userwallet.model.dto.wallet.WalletBalanceResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.wallet.WalletResponse;
import ci.architectjuniors.kobapay.userwallet.model.entity.WalletEntity;

@Mapper(config = MapStructConfig.class)
public interface WalletMapper {

    /** Includes the owner's minimal identity so callers need no second request. */
    @Mapping(target = "userId", source = "user.id")
    @Mapping(target = "ownerFirstName", source = "user.firstName")
    @Mapping(target = "ownerLastName", source = "user.lastName")
    @Mapping(target = "ownerPhoneNumber", source = "user.phoneNumber")
    WalletResponse toResponse(WalletEntity wallet);

    @Mapping(target = "walletId", source = "id")
    WalletBalanceResponse toBalance(WalletEntity wallet);
}

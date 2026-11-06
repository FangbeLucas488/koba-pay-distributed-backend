package ci.architectjuniors.kobapay.userwallet.model.mapper;

import ci.architectjuniors.kobapay.common.mapper.MapStructConfig;

import ci.architectjuniors.kobapay.userwallet.model.dto.user.UserResponse;
import ci.architectjuniors.kobapay.userwallet.model.entity.UserEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = MapStructConfig.class)
public interface UserMapper {

    /**
     * The role enum becomes its name; the wallet id is null when the user has no
     * wallet. The password hash is never exposed.
     */
    @Mapping(target = "walletId", source = "wallet.id")
    UserResponse toResponse(UserEntity user);
}

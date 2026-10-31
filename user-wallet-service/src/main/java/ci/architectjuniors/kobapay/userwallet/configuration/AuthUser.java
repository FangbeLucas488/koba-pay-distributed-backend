package ci.architectjuniors.kobapay.userwallet.configuration;


import ci.architectjuniors.kobapay.userwallet.model.entity.Role;

public record AuthUser(Long id, Role role) {
}
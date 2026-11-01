package ci.architectjuniors.kobapay.userwallet.service;


import ci.architectjuniors.kobapay.userwallet.model.dto.PageResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.UserRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.UserResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.UserUpdateRequest;
import ci.architectjuniors.kobapay.userwallet.model.entity.Role;
import org.springframework.data.domain.Pageable;



/** User business logic. */
public interface UserService {

    /**
     * Creates a user AND their wallet (balance 0, XOF currency) within the same transaction.
     *
     * @throws ci.architectjuniors.kobapay.userwallet.exception.DuplicateResourceException phone number or email already in use
     */
    UserResponse create(UserRequest request);

    /** @throws ci.architectjuniors.kobapay.userwallet.exception.ResourceNotFoundException unknown user */
    UserResponse getById(Long id);

    /** Returns a paginated user list filtered by the optional search term and role. */
    PageResponse<UserResponse> findAll(String search, Role role, Pageable pageable);

    /**
     * Replaces a user's information.
     *
     * @throws ci.architectjuniors.kobapay.userwallet.exception.ResourceNotFoundException unknown user
     * @throws ci.architectjuniors.kobapay.userwallet.exception.DuplicateResourceException phone number or email used by another user
     */
    UserResponse update(Long id, UserUpdateRequest request, Long actingUserId);

    /**
     * Deletes a user and their wallet only if the balance is zero
     * and no transaction exists.
     *
     * @throws ci.architectjuniors.kobapay.userwallet.exception.ResourceNotFoundException unknown user
     * @throws ci.architectjuniors.kobapay.userwallet.exception.BusinessRuleException non-zero balance or existing transaction history
     */
    void delete(Long id, Long actingUserId);

}
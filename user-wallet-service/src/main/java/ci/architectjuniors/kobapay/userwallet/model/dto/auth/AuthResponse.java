package ci.architectjuniors.kobapay.userwallet.model.dto.auth;

import ci.architectjuniors.kobapay.userwallet.model.dto.user.UserResponse;

/**
 * Response returned after register, login or refresh.
 *
 * @param accessToken  short-lived JWT (1h) to send in the "Authorization:
 *                     Bearer ..." header
 * @param tokenType    always "Bearer"
 * @param expiresIn    lifetime of the accessToken, in seconds
 * @param user         user profile (null on a refresh: the client already has
 *                     it)
 * @param refreshToken long-lived token (30 days) to store on the client side.
 *                     It is used ONLY to obtain
 *                     a new accessToken via POST /api/v1/auth/refresh. It
 *                     changes on every use.
 */
public record AuthResponse(String accessToken, String tokenType, long expiresIn, UserResponse user,
                           String refreshToken) {
}
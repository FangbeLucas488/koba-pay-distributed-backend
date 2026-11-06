package ci.architectjuniors.kobapay.userwallet.service.auth;


import ci.architectjuniors.kobapay.userwallet.model.dto.auth.AuthResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.auth.LoginRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.auth.RefreshRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.auth.RegisterRequest;

public interface AuthService {

    /**
     * Creates the account (USER role) and its wallet (0 XOF), registers its
     * credentials in Keycloak, then logs the user in (accessToken + refreshToken).
     *
     * @throws ci.architectjuniors.kobapay.common.exception.DuplicateResourceException
     *         phone number or email already in use
     */
    AuthResponse register(RegisterRequest request);

    /**
     * Authenticates by phone number or email through Keycloak (accessToken + refreshToken).
     *
     * @throws ci.architectjuniors.kobapay.userwallet.exception.InvalidCredentialsException
     *         invalid credentials (message deliberately generic)
     * @throws ci.architectjuniors.kobapay.common.exception.TooManyAttemptsException
     *         account temporarily locked
     */
    AuthResponse login(LoginRequest request);

    /**
     * Exchanges a valid Keycloak refresh token for a new accessToken AND a new
     * refresh token (rotation: the old one becomes unusable). Saves the user from
     * logging in again when their accessToken expires.
     *
     * @throws ci.architectjuniors.kobapay.userwallet.exception.InvalidRefreshTokenException
     *         unknown, expired or already used token, or deleted user
     */
    AuthResponse refresh(RefreshRequest request);

    /**
     * Logs the user out by ending their Keycloak session.
     * No error if the token is unknown: calling logout twice is harmless.
     */
    void logout(String refreshToken);
}
package ci.architectjuniors.kobapay.userwallet.service;


import ci.architectjuniors.kobapay.userwallet.model.dto.AuthResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.LoginRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.RefreshRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.RegisterRequest;

public interface AuthService {

    /**
     * Creates the account (USER role) and its wallet (0 XOF), then logs the
     * user in (accessToken + refreshToken).
     *
     * @throws ci.architectjuniors.kobapay.userwallet.exception.DuplicateResourceException
     *         phone number or email already in use
     */
    AuthResponse register(RegisterRequest request);

    /**
     * Authenticates by phone number or email (accessToken + refreshToken).
     *
     * @throws ci.architectjuniors.kobapay.userwallet.exception.InvalidCredentialsException
     *         invalid credentials (message deliberately generic)
     * @throws ci.architectjuniors.kobapay.userwallet.exception.TooManyAttemptsException
     *         account temporarily locked
     */
    AuthResponse login(LoginRequest request);

    /**
     * Exchanges a valid refresh token for a new accessToken AND a new
     * refresh token
     * (rotation: the old one becomes unusable). Saves the user from logging in
     * again
     * when their accessToken expires.
     *
     * @throws ci.architectjuniors.kobapay.userwallet.exception.InvalidRefreshTokenException
     *         unknown, expired or already used token, or deleted user
     */
    AuthResponse refresh(RefreshRequest request);

    /**
     * Logs the user out by revoking their session (all associated refresh tokens).
     * No error if the token is unknown: calling logout twice is harmless.
     */
    void logout(String refreshToken);
}
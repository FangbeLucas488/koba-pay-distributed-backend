package ci.architectjuniors.kobapay.userwallet.controller;

import ci.architectjuniors.kobapay.common.exception.ApiError;
import ci.architectjuniors.kobapay.common.security.AuthUser;
import ci.architectjuniors.kobapay.userwallet.model.dto.auth.AuthResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.auth.LoginRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.auth.RefreshRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.auth.RegisterRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.user.UserResponse;
import ci.architectjuniors.kobapay.userwallet.service.auth.AuthService;
import ci.architectjuniors.kobapay.userwallet.service.user.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "Registration, login and session renewal (credentials and sessions are managed by Keycloak)")
public class AuthController {

    private final AuthService authService;
    private final UserService userService;

    /**
     * Registers an account and returns its initial access and refresh tokens.
     */
    @Operation(summary = "Register", description = "Creates the account and its wallet (0 XOF), then returns an accessToken and a refreshToken.")
    @SecurityRequirements
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Account created", content = @Content(schema = @Schema(implementation = AuthResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid data", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Phone number or email already in use", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    // Login is now handled by Keycloak (POST /identity-service/token on the
    // gateway), not by User Wallet Service.
    // /**
    // * Authenticates the user and starts a new session.
    // */
    // @Operation(summary = "Login", description = "By phone number or email.
    // Account locked for 15 minutes after 5 failed attempts.")
    // @SecurityRequirements
    // @ApiResponses({
    // @ApiResponse(responseCode = "200", description = "Logged in", content =
    // @Content(schema = @Schema(implementation = AuthResponse.class))),
    // @ApiResponse(responseCode = "400", description = "Invalid data", content =
    // @Content(schema = @Schema(implementation = ApiError.class))),
    // @ApiResponse(responseCode = "401", description = "Invalid credentials",
    // content = @Content(schema = @Schema(implementation = ApiError.class))),
    // @ApiResponse(responseCode = "429", description = "Too many attempts", content
    // = @Content(schema = @Schema(implementation = ApiError.class)))
    // })
    // @PostMapping("/login")
    // public AuthResponse login(@Valid @RequestBody LoginRequest request) {
    // return authService.login(request);
    // }

    // Refresh is now handled by Keycloak (POST /identity-service/token on the
    // gateway), not by User Wallet Service.
    // /**
    // * Rotates the refresh token and returns the renewed session credentials.
    // */
    // @Operation(summary = "Renew the session", description = "Exchanges a valid
    // refreshToken for a new accessToken and a new refreshToken. "
    // + "The old refreshToken becomes unusable: the client must store the new one.
    // "
    // + "Public route: the refreshToken is the credential, so it works even when
    // the accessToken has expired.")
    // @SecurityRequirements
    // @ApiResponses({
    // @ApiResponse(responseCode = "200", description = "Session renewed", content =
    // @Content(schema = @Schema(implementation = AuthResponse.class))),
    // @ApiResponse(responseCode = "400", description = "Missing refreshToken",
    // content = @Content(schema = @Schema(implementation = ApiError.class))),
    // @ApiResponse(responseCode = "401", description = "Invalid, expired or already
    // used refreshToken: the user must log in again", content = @Content(schema =
    // @Schema(implementation = ApiError.class)))
    // })
    // @PostMapping("/refresh")
    // public AuthResponse refresh(@Valid @RequestBody RefreshRequest request) {
    // return authService.refresh(request);
    // }

    // Logout is no longer exposed by User Wallet Service: the session is ended on
    // the client side.
    // /**
    // * Revokes the session identified by the supplied refresh token.
    // */
    // @Operation(summary = "Logout", description = "Ends the Keycloak session.
    // Public route (the refreshToken is the credential); no error if the refresh
    // token is already invalid.")
    // @SecurityRequirements
    // @ApiResponses({
    // @ApiResponse(responseCode = "204", description = "Logged out"),
    // @ApiResponse(responseCode = "400", description = "Missing refreshToken",
    // content = @Content(schema = @Schema(implementation = ApiError.class)))
    // })
    // @PostMapping("/logout")
    // @ResponseStatus(HttpStatus.NO_CONTENT)
    // public void logout(@Valid @RequestBody RefreshRequest request) {
    // authService.logout(request.refreshToken());
    // }

    /**
     * Returns the profile associated with the authenticated principal.
     */
    @Operation(summary = "Profile of the logged-in user")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Profile", content = @Content(schema = @Schema(implementation = UserResponse.class))),
            @ApiResponse(responseCode = "401", description = "Not authenticated", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/me")
    public UserResponse me(@Parameter(hidden = true) @AuthenticationPrincipal AuthUser user) {
        return userService.getById(user.id());
    }
}

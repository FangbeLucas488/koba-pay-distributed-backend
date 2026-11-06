
package ci.architectjuniors.kobapay.userwallet.controller;

import java.net.URI;

import ci.architectjuniors.kobapay.common.security.AuthUser;
import ci.architectjuniors.kobapay.common.exception.ApiError;
import ci.architectjuniors.kobapay.common.dto.PageResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.user.UserRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.user.UserResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.user.UserUpdateRequest;
import ci.architectjuniors.kobapay.common.security.Role;
import ci.architectjuniors.kobapay.userwallet.service.user.UserService;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;


import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Tag(name = "Users", description = "User management (administrators only)")
public class UserController {

    private final UserService userService;

    /** Creates a user and returns the URI of the new resource. */
    @Operation(summary = "Create a user",
            description = "Administrators only. Creates the account with the selected role and automatically creates its wallet with a balance of 0 XOF.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "User created",
                    content = @Content(schema = @Schema(implementation = UserResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid data",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "403", description = "Administrators only",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Phone number or email already in use",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public ResponseEntity<UserResponse> create(@Valid @RequestBody UserRequest request) {
        UserResponse created = userService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    /** Returns a paginated, optionally filtered list of users. */
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public PageResponse<UserResponse> findAll(
            @Parameter(description = "Last name, first name, email, or phone number (partial search)")
            @RequestParam(required = false) String search,
            @Parameter(description = "Filter by role: USER or ADMIN")
            @RequestParam(required = false) Role role,
            @ParameterObject @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return userService.findAll(search, role, pageable);
    }

    /** Returns a user's profile when the caller is an administrator or the user themself. */
    @Operation(summary = "Retrieve a user's profile",
            description = "An administrator can view any profile, while a user can only view their own.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User found",
                    content = @Content(schema = @Schema(implementation = UserResponse.class))),
            @ApiResponse(responseCode = "403", description = "Access denied",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "User not found",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('ADMIN') or #id == principal.id()")
    @GetMapping("/{id}")
    public UserResponse getById(@PathVariable Long id) {
        return userService.getById(id);
    }

    /** Replaces a user's editable profile fields. */
    @Operation(summary = "Update a user",
            description = "Administrators only. Completely replaces the user's information, including the role (PUT). The password cannot be changed here.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User updated",
                    content = @Content(schema = @Schema(implementation = UserResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid data",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "403", description = "Administrators only",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "User not found",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Phone number or email already in use, or attempting to remove one's own administrator role",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    public UserResponse update(@PathVariable Long id,
                               @Valid @RequestBody UserUpdateRequest request,
                               @Parameter(hidden = true) @AuthenticationPrincipal AuthUser currentUser) {
        return userService.update(id, request, currentUser.id());
    }

    /** Deletes a user when business rules allow it. */
    @Operation(summary = "Delete a user",
            description = "Administrators only. Deletes the user and their wallet only if the balance is zero and there is no transaction history. An administrator cannot delete their own account.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "User deleted"),
            @ApiResponse(responseCode = "403", description = "Administrators only",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "User not found",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Non-zero balance, existing transaction history, or attempting to delete one's own account",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id,
                                       @Parameter(hidden = true) @AuthenticationPrincipal AuthUser currentUser) {
        userService.delete(id, currentUser.id());
        return ResponseEntity.noContent().build();
    }
}

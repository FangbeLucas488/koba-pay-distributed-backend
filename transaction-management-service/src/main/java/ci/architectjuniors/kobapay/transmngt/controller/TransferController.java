package ci.architectjuniors.kobapay.transmngt.controller;

import java.net.URI;

import ci.architectjuniors.kobapay.common.security.AuthUser;
import ci.architectjuniors.kobapay.common.exception.ApiError;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionResponse;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransferRequest;
import ci.architectjuniors.kobapay.transmngt.service.transfer.TransferService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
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
@RequestMapping("/api/v1/transfers")
@RequiredArgsConstructor
@Tag(name = "Transfers", description = "Money transfers between KobaPay users")
public class TransferController {

        private final TransferService transferService;

        /** Transfers money from the authenticated user to the requested recipient. */
        @Operation(summary = "Send money to another KobaPay user", description = "Debits the authenticated user's wallet and credits the wallet of the user owning the given "
                        + "phone number, atomically. The sender is always the authenticated user. "
                        + "The recipient sees a deposit mentioning the sender; the sender sees a withdrawal mentioning "
                        + "the recipient. Returns the sender-side transaction.")
        @ApiResponses({
                        @ApiResponse(responseCode = "201", description = "Transfer completed; sender-side transaction", content = @Content(schema = @Schema(implementation = TransactionResponse.class))),
                        @ApiResponse(responseCode = "400", description = "Invalid data (phone number or amount)", content = @Content(schema = @Schema(implementation = ApiError.class))),
                        @ApiResponse(responseCode = "401", description = "Not authenticated", content = @Content(schema = @Schema(implementation = ApiError.class))),
                        @ApiResponse(responseCode = "404", description = "A wallet could not be found", content = @Content(schema = @Schema(implementation = ApiError.class))),
                        @ApiResponse(responseCode = "409", description = "Unknown recipient, transfer to oneself, or concurrent balance update", content = @Content(schema = @Schema(implementation = ApiError.class))),
                        @ApiResponse(responseCode = "422", description = "Insufficient balance", content = @Content(schema = @Schema(implementation = ApiError.class)))
        })
        @PreAuthorize("hasAuthority('SCOPE_transfer:send')")
        @PostMapping
        public ResponseEntity<TransactionResponse> transfer(@Valid @RequestBody TransferRequest request,
                                                            @Parameter(hidden = true) @AuthenticationPrincipal AuthUser currentUser) {
                TransactionResponse sent = transferService.transfer(currentUser.id(), request);
                URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                                .path("/api/v1/transactions/{id}").buildAndExpand(sent.id()).toUri();
                return ResponseEntity.created(location).body(sent);
        }
}

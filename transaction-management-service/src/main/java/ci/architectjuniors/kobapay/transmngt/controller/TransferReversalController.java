package ci.architectjuniors.kobapay.transmngt.controller;

import java.net.URI;
import java.util.UUID;

import ci.architectjuniors.kobapay.common.exception.ApiError;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionResponse;
import ci.architectjuniors.kobapay.transmngt.service.transferReversal.TransferReversalService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** Back-office endpoint used by an administrator after a customer reports a transfer to the wrong person. */
@RestController
@RequestMapping("/api/v1/transfers")
@RequiredArgsConstructor
@Tag(name = "Transfers", description = "Money transfers between KobaPay users")
public class TransferReversalController {

    private final TransferReversalService transferReversalService;

    /** Reverses an eligible transfer and returns the sender's refund transaction. */
    @Operation(summary = "Reverse a transfer (admin only)", description = "Takes the money back from the recipient and refunds the sender. "
            + "Only the sender's last transaction can be reversed, only once, and only if the recipient "
            + "still has the money. The original transactions are kept and flagged as reversed. "
            + "Returns the refund transaction of the sender.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Transfer reversed; sender-side refund transaction", content = @Content(schema = @Schema(implementation = TransactionResponse.class))),
            @ApiResponse(responseCode = "404", description = "Transfer not found", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Already reversed, not the sender's last transaction, or concurrent balance update", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "The recipient no longer has enough balance", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('ADMIN') and hasAuthority('SCOPE_transfer:reverse')")
    @PostMapping("/{transferReference}/reversal")
    public ResponseEntity<TransactionResponse> reverse(@PathVariable UUID transferReference) {
        TransactionResponse refund = transferReversalService.reverse(transferReference);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/transactions/{id}").buildAndExpand(refund.id()).toUri();
        return ResponseEntity.created(location).body(refund);
    }
}

package ci.architectjuniors.kobapay.transmngt.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(description = "Update a transaction: only the description can be modified")
public record TransactionUpdateRequest(
        @Schema(description = "New description", example = "October salary deposit")
        @Size(max = 255, message = "The description must not exceed 255 characters") String description) {
}

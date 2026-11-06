package ci.architectjuniors.kobapay.common.dto;

import java.util.List;

import org.springframework.data.domain.Page;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Réponse paginée")
public record PageResponse<T>(
        @Schema(description = "Éléments de la page") List<T> content,
        @Schema(description = "Numéro de page (base 0)", example = "0") int page,
        @Schema(description = "Taille de la page", example = "20") int size,
        @Schema(description = "Nombre total d'éléments", example = "42") long totalElements,
        @Schema(description = "Nombre total de pages", example = "3") int totalPages) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}

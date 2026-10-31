package ci.architectjuniors.kobapay.transmngt.model.mapper;

import org.mapstruct.MapperConfig;
import org.mapstruct.ReportingPolicy;

/**
 * Réglages communs à tous les mappers MapStruct de ce service.
 *
 * <ul>
 *   <li>{@code componentModel = "spring"} : les mappers générés sont des beans Spring injectables.</li>
 *   <li>{@code unmappedTargetPolicy = ERROR} : ajouter un champ à un record de réponse sans le mapper
 *       casse la compilation au lieu de renvoyer {@code null} en silence.</li>
 * </ul>
 */
@MapperConfig(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface MapStructConfig {
}

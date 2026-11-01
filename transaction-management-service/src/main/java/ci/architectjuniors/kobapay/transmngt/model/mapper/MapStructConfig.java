package ci.architectjuniors.kobapay.transmngt.model.mapper;

import org.mapstruct.MapperConfig;
import org.mapstruct.ReportingPolicy;

/**
 * Shared MapStruct settings for this service's mappers.
 *
 * <ul>
 *   <li>{@code componentModel = "spring"}: generated mappers are injectable Spring beans.</li>
 *   <li>{@code unmappedTargetPolicy = ERROR}: adding an unmapped response field fails compilation
 *       instead of silently returning {@code null}.</li>
 * </ul>
 */
@MapperConfig(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface MapStructConfig {
}

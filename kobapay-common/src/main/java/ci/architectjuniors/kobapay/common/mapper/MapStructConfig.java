package ci.architectjuniors.kobapay.common.mapper;

import org.mapstruct.MapperConfig;
import org.mapstruct.ReportingPolicy;

/**
 * Settings shared by every MapStruct mapper of the application.
 *
 * <ul>
 *   <li>{@code componentModel = "spring"}: generated mappers are Spring beans, injectable by interface.</li>
 *   <li>{@code unmappedTargetPolicy = ERROR}: adding a field to a response record without mapping it
 *       breaks the build instead of silently returning {@code null}.</li>
 * </ul>
 */
@MapperConfig(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface MapStructConfig {
}

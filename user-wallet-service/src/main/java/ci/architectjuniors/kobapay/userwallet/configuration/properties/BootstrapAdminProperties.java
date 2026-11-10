package ci.architectjuniors.kobapay.userwallet.configuration.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * First administrator created at startup ({@code koba-pay.bootstrap-admin.*}). Nothing is created while
 * {@code email} is empty.
 *
 * @param email     login email of the administrator
 * @param phone     phone number (any accepted format)
 * @param password  initial password
 * @param firstName first name stored in the profile
 * @param lastName  last name stored in the profile
 */
@ConfigurationProperties(prefix = "koba-pay.bootstrap-admin")
public record BootstrapAdminProperties(
        @DefaultValue("") String email,
        @DefaultValue("") String phone,
        @DefaultValue("") String password,
        @DefaultValue("Admin") String firstName,
        @DefaultValue("KobaPay") String lastName) {

    @Override
    public String toString() { // never expose the password in logs
        return "BootstrapAdminProperties[email=" + email + ", phone=" + phone + ", password=***]";
    }
}

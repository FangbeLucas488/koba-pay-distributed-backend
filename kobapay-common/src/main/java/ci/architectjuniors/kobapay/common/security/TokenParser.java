package ci.architectjuniors.kobapay.common.security;

import java.util.Optional;

/** Turns a raw bearer token into the authenticated caller. */
public interface TokenParser {

    /** Returns an empty result for any invalid, expired, forged or malformed token. */
    Optional<AuthUser> parse(String token);
}

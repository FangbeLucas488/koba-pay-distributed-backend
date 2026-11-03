package ci.architectjuniors.kobapay.userwallet.service.auth;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/** Reads the configured RSA public key. Error messages never contain key material. */
public final class ServiceKeys {

    private ServiceKeys() {
    }

    /** Accepts a Base64 X.509 (SubjectPublicKeyInfo) DER value, or the same key wrapped in PEM lines. */
   public  static PublicKey publicKey(String raw) {
        try {
            byte[] der = Base64.getDecoder().decode(
                    raw.replaceAll("-----(BEGIN|END) [A-Z ]+-----", "").replaceAll("\\s+", ""));
            return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException(
                    "koba-pay.service-jwt.public-key is not a valid RSA public key (expected X.509 / SubjectPublicKeyInfo)", e);
        }
    }
}

package ci.architectjuniors.kobapay.transmngt.service;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;

/** Reads the configured RSA private key. Error messages never contain key material. */
public final class ServiceKeys {

    private static final String HINT = "koba-pay.service-jwt.private-key must be an RSA private key in PKCS#8 format "
            + "(Base64 DER or PEM). Generate it with: openssl pkcs8 -topk8 -nocrypt -in key.pem -outform DER | openssl base64 -A";

    private ServiceKeys() {
    }

    public static PrivateKey privateKey(String raw) {
        try {
            byte[] der = Base64.getDecoder().decode(
                    raw.replaceAll("-----(BEGIN|END) [A-Z ]+-----", "").replaceAll("\\s+", ""));
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            // A PKCS#1 key ("BEGIN RSA PRIVATE KEY") lands here too: Java only reads PKCS#8.
            throw new IllegalStateException(HINT, e);
        }
    }
}

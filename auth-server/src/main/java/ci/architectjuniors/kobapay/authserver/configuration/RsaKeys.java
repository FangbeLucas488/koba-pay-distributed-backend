package ci.architectjuniors.kobapay.authserver.configuration;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.util.Base64;

/** Reads the configured RSA private key. Error messages never contain key material. */
final class RsaKeys {

    private static final String HINT = "koba-pay.auth-server.private-key must be an RSA private key in PKCS#8 format "
            + "(Base64 DER or PEM). Generate it with: openssl pkcs8 -topk8 -nocrypt -in key.pem -outform DER | openssl base64 -A";

    private RsaKeys() {
    }

    static RSAPrivateCrtKey privateKey(String raw) {
        try {
            byte[] der = Base64.getDecoder().decode(
                    raw.replaceAll("-----(BEGIN|END) [A-Z ]+-----", "").replaceAll("\\s+", ""));
            // A PKCS#1 key ("BEGIN RSA PRIVATE KEY") fails here too: Java only reads PKCS#8.
            return (RSAPrivateCrtKey) KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (GeneralSecurityException | IllegalArgumentException | ClassCastException e) {
            throw new IllegalStateException(HINT, e);
        }
    }

    /** The public half of an RSA private key: modulus and public exponent are stored inside it. */
    static RSAPublicKey publicKeyOf(RSAPrivateCrtKey privateKey) {
        try {
            return (RSAPublicKey) KeyFactory.getInstance("RSA")
                    .generatePublic(new RSAPublicKeySpec(privateKey.getModulus(), privateKey.getPublicExponent()));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Cannot derive the public key from the configured private key", e);
        }
    }
}

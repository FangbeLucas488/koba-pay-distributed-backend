
package ci.architectjuniors.kobapay.common.validation;

public final class Patterns {
    /**
     * Ivorian mobile phone number: 10 digits (01/05/07), with an optional +225 or 00225 prefix.
     */
    public static final String PHONE_CI = "^(\\+225|00225)?(01|05|07)\\d{8}$";

    /** Letters (including accented characters), spaces, apostrophes, and hyphens: blocks HTML/script input. */
    public static final String PERSON_NAME = "^\\p{L}[\\p{L} '\\-]*$";

    /**
     * 8-64 printable ASCII characters, including at least one letter and one digit
     * (BCrypt limit: 72 bytes).
     */
    public static final String PASSWORD = "^(?=.*[A-Za-z])(?=.*\\d)[\\x20-\\x7E]{8,64}$";

    private Patterns() {
    }
}

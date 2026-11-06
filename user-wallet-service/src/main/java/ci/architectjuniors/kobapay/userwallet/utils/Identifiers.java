
package ci.architectjuniors.kobapay.userwallet.utils;

import java.util.Locale;

public final class Identifiers {
    private Identifiers() {
    }

    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Always uses the +225XXXXXXXXXX format to prevent duplicates such as
     * "0701020304" and "+2250701020304".
     */
    public static String normalizePhone(String raw) {
        String p = raw.trim();
        if (p.startsWith("+225"))
            p = p.substring(4);
        else if (p.startsWith("00225"))
            p = p.substring(5);
        return "+225" + p;
    }
}

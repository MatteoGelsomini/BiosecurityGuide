package com.mg.biosecurityguide.data;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** The reviewed privacy policy is a separate, literal offline document, not a licence. */
public final class PrivacyPolicy {
    public static final String ONLINE_URL = "https://matteogelsomini.com/apps/biosecurity-guide-au/privacy.html";
    public static final String LOAD_ERROR = "The bundled privacy policy could not be loaded. Please reinstall this version of the app.";

    private PrivacyPolicy() { }

    public static String read() throws IOException {
        try (InputStream stream = PrivacyPolicy.class.getResourceAsStream("/biosecurity/privacy-policy.txt")) {
            if (stream == null) throw new IOException("The bundled privacy policy is missing");
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}

package com.mg.biosecurityguide.data;

import org.junit.Test;
import static org.junit.Assert.*;

public class PrivacyPolicyTest {
    @Test public void completeReviewedPolicyLoadsOfflineWithTheCorrectIdentityAndSupportRoute() throws Exception {
        String text = PrivacyPolicy.read();
        assertTrue(text.startsWith("Privacy Policy — Biosecurity Guide AU\n"));
        assertTrue(text.contains("com.mg.biosecurityguide"));
        assertTrue(text.contains("support@matteogelsomini.com"));
        assertTrue(text.contains("1. About this policy"));
        assertTrue(text.contains("9. Reading this policy online"));
        assertTrue(text.length() > 4500);
        assertFalse(text.contains("DRAFT"));
        assertEquals("https://matteogelsomini.com/apps/biosecurity-guide-au/privacy", PrivacyPolicy.ONLINE_URL);
        assertNull("Privacy is separate from licensing", LicenceNotices.find("privacy-policy"));
    }

    @Test public void policyExplainsLocalStatePlatformExceptionsAndSeparateSupportHandling() throws Exception {
        String text = PrivacyPolicy.read();
        assertTrue(text.contains("up to 12 recently viewed guide identifiers"));
        assertTrue(text.contains("up to 500 recently shown question identifiers"));
        assertTrue(text.contains("including your answer selections"));
        assertTrue(text.contains("does not promise that those services can never transfer or restore app data"));
        assertTrue(text.contains("does not apply a separate encryption layer"));
        assertTrue(text.contains("Matteo Gelsomini Privacy Notice: https://matteogelsomini.com/privacy"));
        assertTrue(text.contains("These website requests are separate from the offline app"));
    }
}

package com.example.focus;

import com.example.focus.engine.AppSessionEngine;

import org.junit.Assert;
import org.junit.Test;

public class AppSessionEngineTest {

    @Test
    public void testCreateAndExpireTimedSession() {
        long now = 1_000_000L;
        AppSessionEngine.AppSession s = AppSessionEngine.createSession("com.instagram.android", "Instagram", 5, now);

        Assert.assertFalse(s.isUnlimited());
        Assert.assertTrue(AppSessionEngine.isSessionActive(s, "com.instagram.android", now));
        Assert.assertTrue(AppSessionEngine.isSessionActive(s, "com.instagram.android", now + 4 * 60_000L));
        Assert.assertFalse(AppSessionEngine.isSessionExpired(s, "com.instagram.android", now + 4 * 60_000L));
        Assert.assertFalse(AppSessionEngine.isSessionActive(s, "com.google.android.youtube", now));

        long expiry = now + 5 * 60_000L;
        Assert.assertFalse(AppSessionEngine.isSessionActive(s, "com.instagram.android", expiry));
        Assert.assertTrue(AppSessionEngine.isSessionExpired(s, "com.instagram.android", expiry));
    }

    @Test
    public void testExtendSessionAddsFromNowWhenExpired() {
        long start = 1_000_000L;
        AppSessionEngine.AppSession expired = AppSessionEngine.createSession("com.google.android.youtube", "YouTube", 2, start);
        long later = start + 10 * 60_000L;

        AppSessionEngine.AppSession extended = AppSessionEngine.extendSession(expired, "com.google.android.youtube", "YouTube", 5, later);
        Assert.assertEquals(7, extended.allocatedMinutes);
        Assert.assertEquals(later + 5 * 60_000L, extended.expiresAtWallMs);
        Assert.assertTrue(AppSessionEngine.isSessionActive(extended, "com.google.android.youtube", later + 60_000L));
    }

    @Test
    public void testUnlimitedSessionNeverExpires() {
        long now = 5_000L;
        AppSessionEngine.AppSession u = AppSessionEngine.createSession("com.example.reader", "Reader", 0, now);
        Assert.assertTrue(u.isUnlimited());
        Assert.assertTrue(AppSessionEngine.isSessionActive(u, "com.example.reader", now + 999_999_999L));
        Assert.assertFalse(AppSessionEngine.isSessionExpired(u, "com.example.reader", now + 999_999_999L));
        Assert.assertEquals(-1L, AppSessionEngine.getRemainingMs(u, now));
    }

    @Test
    public void testFormatRemaining() {
        Assert.assertEquals("05:00", AppSessionEngine.formatRemaining(5 * 60_000L));
        Assert.assertEquals("00:05", AppSessionEngine.formatRemaining(4_200L));
        Assert.assertEquals("1:02:03", AppSessionEngine.formatRemaining((3600 + 120 + 3) * 1000L));
    }

    @Test
    public void testExemptPackages() {
        Assert.assertTrue(AppSessionEngine.isExemptFromDefaultMindfulDelay("com.example.focus", "com.example.focus"));
        Assert.assertTrue(AppSessionEngine.isExemptFromDefaultMindfulDelay("com.android.settings", "com.example.focus"));
        Assert.assertTrue(AppSessionEngine.isExemptFromDefaultMindfulDelay("com.android.systemui", "com.example.focus"));
        Assert.assertFalse(AppSessionEngine.isExemptFromDefaultMindfulDelay("com.instagram.android", "com.example.focus"));
        Assert.assertFalse(AppSessionEngine.isExemptFromDefaultMindfulDelay("com.google.android.youtube", "com.example.focus"));
    }

    @Test
    public void testPaymentAndBankingAppsExempted() {
        Assert.assertTrue(AppSessionEngine.isPaymentOrBankingApp("com.google.android.apps.nbu.paisa.user"));
        Assert.assertTrue(AppSessionEngine.isPaymentOrBankingApp("com.google.android.apps.walletnfcrel"));
        Assert.assertTrue(AppSessionEngine.isPaymentOrBankingApp("com.phonepe.app"));
        Assert.assertTrue(AppSessionEngine.isPaymentOrBankingApp("net.one97.paytm"));
        Assert.assertTrue(AppSessionEngine.isPaymentOrBankingApp("in.org.npci.upiapp"));
        Assert.assertTrue(AppSessionEngine.isPaymentOrBankingApp("com.paypal.android.p2pmobile"));
        Assert.assertTrue(AppSessionEngine.isExemptFromDefaultMindfulDelay(
                "com.google.android.apps.nbu.paisa.user", "com.example.focus"));

        Assert.assertFalse(AppSessionEngine.isPaymentOrBankingApp("com.instagram.android"));
        Assert.assertFalse(AppSessionEngine.isPaymentOrBankingApp("com.google.android.youtube"));
        Assert.assertFalse(AppSessionEngine.isPaymentOrBankingApp("com.android.chrome"));
    }
}

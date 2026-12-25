package com.example.focus;

import com.example.focus.engine.AppSessionEngine;

import org.junit.Assert;
import org.junit.Test;

public class AppSessionEngineTest {

    @Test
    public void testBackgroundTimeDoesNotCount() {
        long start = 1_000_000L;
        AppSessionEngine.AppSession s = AppSessionEngine.createSession("com.instagram.android", "Instagram", 5, start);

        // Starts paused until foreground on screen
        Assert.assertFalse(s.isRunning());
        Assert.assertEquals(5 * 60_000L, AppSessionEngine.getRemainingMs(s, start + 600_000L));

        // Enter foreground -> counts down
        s = AppSessionEngine.resumeSession(s, "com.instagram.android", start);
        Assert.assertTrue(s.isRunning());
        Assert.assertEquals(3 * 60_000L, AppSessionEngine.getRemainingMs(s, start + 2 * 60_000L));

        // Move to background / screen off after 2 minutes of foreground use
        s = AppSessionEngine.pauseSession(s, start + 2 * 60_000L);
        Assert.assertFalse(s.isRunning());
        Assert.assertEquals(3 * 60_000L, AppSessionEngine.getRemainingMs(s, start + 20 * 60_000L));
        Assert.assertTrue(AppSessionEngine.isSessionActive(s, "com.instagram.android", start + 20 * 60_000L));
        Assert.assertFalse(AppSessionEngine.isSessionExpired(s, "com.instagram.android", start + 20 * 60_000L));

        // Return to foreground 20 minutes later -> still has full 3 minutes left!
        long resumeAt = start + 22 * 60_000L;
        s = AppSessionEngine.resumeSession(s, "com.instagram.android", resumeAt);
        Assert.assertEquals(60_000L, AppSessionEngine.getRemainingMs(s, resumeAt + 2 * 60_000L));
        Assert.assertFalse(AppSessionEngine.isSessionExpired(s, "com.instagram.android", resumeAt + 2 * 60_000L));

        // Expires once total FOREGROUND time hits 5 minutes
        Assert.assertTrue(AppSessionEngine.isSessionExpired(s, "com.instagram.android", resumeAt + 3 * 60_000L));
    }

    @Test
    public void testExtendSessionAddsFromRemaining() {
        long start = 1_000_000L;
        AppSessionEngine.AppSession s = AppSessionEngine.createSession("com.google.android.youtube", "YouTube", 2, start);
        s = AppSessionEngine.resumeSession(s, "com.google.android.youtube", start);
        // Use 1 minute, 1 minute left
        s = AppSessionEngine.pauseSession(s, start + 60_000L);

        AppSessionEngine.AppSession extended = AppSessionEngine.extendSession(s, "com.google.android.youtube", "YouTube", 5, start + 300_000L);
        Assert.assertEquals(7, extended.allocatedMinutes);
        Assert.assertEquals(6 * 60_000L, AppSessionEngine.getRemainingMs(extended, start + 300_000L));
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
    public void testExemptPackagesAndPayments() {
        Assert.assertTrue(AppSessionEngine.isExemptFromDefaultMindfulDelay("com.example.focus", "com.example.focus"));
        Assert.assertTrue(AppSessionEngine.isExemptFromDefaultMindfulDelay("com.android.settings", "com.example.focus"));
        Assert.assertTrue(AppSessionEngine.isExemptFromDefaultMindfulDelay("com.android.systemui", "com.example.focus"));
        Assert.assertTrue(AppSessionEngine.isPaymentOrBankingApp("com.google.android.apps.nbu.paisa.user"));
        Assert.assertTrue(AppSessionEngine.isPaymentOrBankingApp("com.phonepe.app"));
        Assert.assertTrue(AppSessionEngine.isPaymentOrBankingApp("net.one97.paytm"));
        Assert.assertFalse(AppSessionEngine.isPaymentOrBankingApp("com.instagram.android"));
        Assert.assertFalse(AppSessionEngine.isExemptFromDefaultMindfulDelay("com.google.android.youtube", "com.example.focus"));
    }
}

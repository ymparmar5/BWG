package com.example.focus;

import com.example.focus.engine.ShortsReelCounterEngine;

import org.junit.Assert;
import org.junit.Test;

public class ShortsReelCounterEngineTest {

    @Test
    public void testDeduplicatesSameClipAndCountsNextClip() {
        ShortsReelCounterEngine engine = new ShortsReelCounterEngine();
        String pkg = "com.google.android.youtube";

        // Entering Shorts feed counts clip #1
        Assert.assertTrue(engine.shouldIncrement(pkg, true, "alice coding tips", false, 1000L));
        // Repeated content event on same clip does NOT double count
        Assert.assertFalse(engine.shouldIncrement(pkg, true, "alice coding tips", false, 2000L));
        Assert.assertFalse(engine.shouldIncrement(pkg, true, "alice coding tips", false, 5000L));
        // Too-fast flicker with different fp is debounced
        Assert.assertFalse(engine.shouldIncrement(pkg, true, "bob workout routine", false, 5200L));
        // Genuine swipe to clip #2 after debounce counts
        Assert.assertTrue(engine.shouldIncrement(pkg, true, "bob workout routine", true, 6500L));
        // Brief leave and re-enter same clip within 4s does NOT double count
        Assert.assertFalse(engine.shouldIncrement(pkg, false, "", false, 7000L));
        Assert.assertFalse(engine.shouldIncrement(pkg, true, "bob workout routine", false, 8000L));
        // Re-entering later counts again
        Assert.assertFalse(engine.shouldIncrement(pkg, false, "", false, 9000L));
        Assert.assertTrue(engine.shouldIncrement(pkg, true, "charlie chess puzzle", false, 12000L));
    }

    @Test
    public void testScrollFallbackAndFingerprintNormalization() {
        ShortsReelCounterEngine engine = new ShortsReelCounterEngine();
        String pkg = "com.instagram.android";

        Assert.assertTrue(engine.shouldIncrement(pkg, true, "", false, 1000L));
        Assert.assertFalse(engine.shouldIncrement(pkg, true, "", true, 1500L));
        Assert.assertTrue(engine.shouldIncrement(pkg, true, "", true, 3000L));

        String fp1 = ShortsReelCounterEngine.normalizeFingerprintText("Cooking Pasta 12.4K likes 0:42");
        String fp2 = ShortsReelCounterEngine.normalizeFingerprintText("Cooking Pasta 12.5K likes 0:43");
        Assert.assertEquals(fp1, fp2);
    }
}

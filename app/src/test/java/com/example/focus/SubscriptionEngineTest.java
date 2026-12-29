package com.example.focus;

import com.example.focus.engine.SubscriptionEngine;
import com.example.focus.engine.SubscriptionEngine.SubscriptionState;

import org.junit.Assert;
import org.junit.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

public class SubscriptionEngineTest {

    @Test
    public void testGenerateUniqueUsernameFormatAndVariety() {
        Random rng = new Random(42L);
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            String handle = SubscriptionEngine.generateUniqueUsername(1766966400000L + i * 1000L, rng);
            Assert.assertTrue("Handle format mismatch: " + handle,
                    handle.matches("[a-z]+_[a-z]+_[0-9]{4}"));
            seen.add(handle);
        }
        Assert.assertTrue("Handles should vary", seen.size() >= 18);
    }

    @Test
    public void testStaticPurchaseAndExpiryAndReuseUsername() {
        long now = 1766966400000L;
        SubscriptionState monthly = SubscriptionEngine.completeStaticPurchase(
                SubscriptionEngine.PLAN_MONTHLY, "", now, new Random(7L));
        Assert.assertTrue(monthly.paid);
        Assert.assertTrue(monthly.isActive(now + 10_000L));
        Assert.assertFalse(monthly.isActive(now + 31L * 86_400_000L));
        Assert.assertTrue(monthly.getDisplayHandle().startsWith("@"));

        // Upgrading to lifetime reuses existing username and never expires
        SubscriptionState lifetime = SubscriptionEngine.completeStaticPurchase(
                SubscriptionEngine.PLAN_LIFETIME, monthly.username, now, new Random(9L));
        Assert.assertEquals(monthly.username, lifetime.username);
        Assert.assertEquals(0L, lifetime.expiresAtMs);
        Assert.assertTrue(lifetime.isActive(now + 3650L * 86_400_000L));
        Assert.assertEquals("Lifetime access", lifetime.getFormattedExpiry());

        // JSON round-trip
        SubscriptionState restored = SubscriptionState.fromJson(lifetime.toJson().toString());
        Assert.assertTrue(restored.paid);
        Assert.assertEquals(lifetime.username, restored.username);
        Assert.assertEquals(SubscriptionEngine.PLAN_LIFETIME, restored.planId);
        Assert.assertFalse(SubscriptionState.fromJson("").isActive(now));
    }
}

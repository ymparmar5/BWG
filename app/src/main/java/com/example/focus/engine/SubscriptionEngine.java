package com.example.focus.engine;

import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Pure-JVM subscription state & unique username generator.
 * Currently runs in static/local mode so payment completion and handle creation
 * work offline before wiring a Node.js backend + real billing provider.
 * The JSON shape matches what a real backend verify endpoint will return.
 */
public class SubscriptionEngine {

    public static final String PLAN_MONTHLY = "monthly";
    public static final String PLAN_YEARLY = "yearly";
    public static final String PLAN_LIFETIME = "lifetime";

    public static final String SOURCE_STATIC_LOCAL = "static_local";
    private static final long DAY_MS = 86_400_000L;

    private static final String[] ADJECTIVES = {
            "calm", "steady", "quiet", "clear", "sharp", "still",
            "bright", "deep", "pure", "swift", "bold", "wise",
            "kind", "true", "fresh", "zen", "noble", "lucid"
    };

    private static final String[] NOUNS = {
            "falcon", "pine", "river", "oak", "summit", "compass",
            "cedar", "lotus", "horizon", "breeze", "owl", "stream",
            "beacon", "maple", "stone", "wave", "anchor", "peak"
    };

    public static class PlanOption {
        public final String id;
        public final String name;
        public final String priceLabel;
        public final String subtitle;
        public final int durationDays; // 0 = lifetime

        public PlanOption(String id, String name, String priceLabel, String subtitle, int durationDays) {
            this.id = id;
            this.name = name;
            this.priceLabel = priceLabel;
            this.subtitle = subtitle;
            this.durationDays = durationDays;
        }
    }

    public static List<PlanOption> getPlans() {
        return Arrays.asList(
                new PlanOption(PLAN_MONTHLY, "Monthly", "₹149 / month", "30 days access · Demo price", 30),
                new PlanOption(PLAN_YEARLY, "Yearly", "₹999 / year", "365 days access · Best value", 365),
                new PlanOption(PLAN_LIFETIME, "Lifetime", "₹2,499 once", "One-time unlock · Never expires", 0)
        );
    }

    public static PlanOption findPlan(String planId) {
        for (PlanOption option : getPlans()) {
            if (option.id.equals(planId)) return option;
        }
        return getPlans().get(1); // default to Yearly
    }

    public static class SubscriptionState {
        public final boolean paid;
        public final String planId;
        public final String planName;
        public final String username;
        public final long purchasedAtMs;
        public final long expiresAtMs; // 0 = lifetime
        public final String source;

        public SubscriptionState(boolean paid,
                                 String planId,
                                 String planName,
                                 String username,
                                 long purchasedAtMs,
                                 long expiresAtMs,
                                 String source) {
            this.paid = paid;
            this.planId = planId != null ? planId : "";
            this.planName = planName != null ? planName : "";
            this.username = username != null ? username : "";
            this.purchasedAtMs = Math.max(0L, purchasedAtMs);
            this.expiresAtMs = Math.max(0L, expiresAtMs);
            this.source = source != null ? source : SOURCE_STATIC_LOCAL;
        }

        public static SubscriptionState free() {
            return new SubscriptionState(false, "", "Free", "", 0L, 0L, SOURCE_STATIC_LOCAL);
        }

        public boolean isActive(long nowMs) {
            if (!paid) return false;
            return expiresAtMs == 0L || nowMs < expiresAtMs;
        }

        public String getFormattedExpiry() {
            if (!paid) return "Not subscribed";
            if (expiresAtMs == 0L) return "Lifetime access";
            return "Valid until " + new SimpleDateFormat("dd MMM yyyy", Locale.US).format(new Date(expiresAtMs));
        }

        public String getDisplayHandle() {
            return username.isEmpty() ? "" : "@" + username;
        }

        public JSONObject toJson() {
            JSONObject obj = new JSONObject();
            try {
                obj.put("paid", paid);
                obj.put("planId", planId);
                obj.put("planName", planName);
                obj.put("username", username);
                obj.put("purchasedAtMs", purchasedAtMs);
                obj.put("expiresAtMs", expiresAtMs);
                obj.put("source", source);
            } catch (JSONException ignored) {}
            return obj;
        }

        public static SubscriptionState fromJson(String raw) {
            if (raw == null || raw.trim().isEmpty()) {
                return free();
            }
            try {
                JSONObject obj = new JSONObject(raw);
                return new SubscriptionState(
                        obj.optBoolean("paid", false),
                        obj.optString("planId", ""),
                        obj.optString("planName", ""),
                        obj.optString("username", ""),
                        obj.optLong("purchasedAtMs", 0L),
                        obj.optLong("expiresAtMs", 0L),
                        obj.optString("source", SOURCE_STATIC_LOCAL)
                );
            } catch (JSONException e) {
                return free();
            }
        }
    }

    /**
     * Generates a friendly, unique-style handle such as "calm_falcon_4821"
     * (mirrors future backend username generation; safe for under-18 users).
     */
    public static String generateUniqueUsername(long nowMs, Random rng) {
        Random random = rng != null ? rng : new Random();
        String adj = ADJECTIVES[random.nextInt(ADJECTIVES.length)];
        String noun = NOUNS[random.nextInt(NOUNS.length)];
        int timePart = (int) (Math.abs(nowMs / 1000L) % 90L);
        int randPart = random.nextInt(100);
        int suffix = 1000 + ((timePart * 97 + randPart * 13 + random.nextInt(9000)) % 9000);
        return adj + "_" + noun + "_" + suffix;
    }

    /**
     * Completes a static/local purchase immediately and assigns a handle if none exists yet.
     */
    public static SubscriptionState completeStaticPurchase(String planId,
                                                           String existingUsername,
                                                           long nowMs,
                                                           Random rng) {
        PlanOption plan = findPlan(planId);
        String username = (existingUsername != null && !existingUsername.trim().isEmpty())
                ? existingUsername.trim().toLowerCase(Locale.US)
                : generateUniqueUsername(nowMs, rng);
        long expiresAt = plan.durationDays > 0 ? (nowMs + plan.durationDays * DAY_MS) : 0L;
        return new SubscriptionState(
                true,
                plan.id,
                plan.name,
                username,
                nowMs,
                expiresAt,
                SOURCE_STATIC_LOCAL
        );
    }
}

package com.example.focus.engine;

import java.util.HashMap;
import java.util.Map;

/**
 * Pure, testable deduplication state machine for counting distinct YouTube Shorts
 * and Instagram Reels viewed when blocking is disabled.
 */
public class ShortsReelCounterEngine {

    public static final long MIN_FP_CHANGE_INTERVAL_MS = 1400L;
    public static final long MIN_SCROLL_FALLBACK_INTERVAL_MS = 1800L;

    public static class ChannelState {
        public boolean active = false;
        public String lastFingerprint = "";
        public long lastCountTimeMs = 0L;
    }

    private final Map<String, ChannelState> states = new HashMap<>();

    private ChannelState getState(String packageName) {
        ChannelState st = states.get(packageName);
        if (st == null) {
            st = new ChannelState();
            states.put(packageName, st);
        }
        return st;
    }

    /**
     * Call whenever a Shorts/Reels player frame is inspected.
     *
     * @param packageName   e.g. "com.google.android.youtube" or "com.instagram.android"
     * @param isInShortFeed true if the current screen shows an active Short/Reel player
     * @param fingerprint   normalized caption/author hash or text (may be empty)
     * @param isScrollEvent true if triggered by a vertical TYPE_VIEW_SCROLLED event
     * @param nowMs         monotonic timestamp (e.g. SystemClock.elapsedRealtime())
     * @return true if this event should increment the watched counter by 1
     */
    public synchronized boolean shouldIncrement(String packageName,
                                                boolean isInShortFeed,
                                                String fingerprint,
                                                boolean isScrollEvent,
                                                long nowMs) {
        if (packageName == null || packageName.isEmpty()) return false;
        ChannelState st = getState(packageName);

        if (!isInShortFeed) {
            st.active = false;
            return false;
        }

        String fp = fingerprint != null ? fingerprint.trim() : "";

        // Case 1: Newly entered the Shorts/Reels feed
        if (!st.active) {
            st.active = true;
            // Avoid re-counting the exact same video after a brief overlay/pause within 4s
            if (!fp.isEmpty() && fp.equals(st.lastFingerprint) && (nowMs - st.lastCountTimeMs) < 4000L) {
                return false;
            }
            if (!fp.isEmpty()) {
                st.lastFingerprint = fp;
            }
            st.lastCountTimeMs = nowMs;
            return true;
        }

        // Case 2: User swiped to a clip with a different content fingerprint
        if (!fp.isEmpty() && !fp.equals(st.lastFingerprint)) {
            if ((nowMs - st.lastCountTimeMs) >= MIN_FP_CHANGE_INTERVAL_MS) {
                st.lastFingerprint = fp;
                st.lastCountTimeMs = nowMs;
                return true;
            }
            return false;
        }

        // Case 3: Fallback when clip text/author is absent or unchanged across a vertical scroll gesture
        if (isScrollEvent && fp.isEmpty() && (nowMs - st.lastCountTimeMs) >= MIN_SCROLL_FALLBACK_INTERVAL_MS) {
            st.lastCountTimeMs = nowMs;
            return true;
        }

        return false;
    }

    public synchronized void onLeftApp(String packageName) {
        if (packageName == null) return;
        ChannelState st = states.get(packageName);
        if (st != null) {
            st.active = false;
        }
    }

    /**
     * Normalizes caption/author text by stripping digits and punctuation bursts so dynamic
     * counters (likes, views, timestamps) do not cause duplicate counts for the same clip.
     */
    public static String normalizeFingerprintText(String raw) {
        if (raw == null) return "";
        String cleaned = raw.toLowerCase(java.util.Locale.US)
                .replaceAll("[0-9]+", "")
                .replaceAll("[^a-z@# ]+", " ")
                .replaceAll("\\s+", " ")
                .trim();
        if (cleaned.length() > 140) {
            cleaned = cleaned.substring(0, 140);
        }
        return cleaned;
    }
}

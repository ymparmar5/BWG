package com.example.focus.engine;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class RuleMatcherEngine {

    private static final int MAX_SCAN_DEPTH = 60;
    private static final int MIN_VISIBLE_WIDTH_PX = 60;
    private static final int MIN_VISIBLE_HEIGHT_PX = 4;

    /**
     * Testable node abstraction for unit tests.
     */
    public static class InspectableNode {
        public final String viewId;
        public final String contentDescription;
        public final String text;
        public final String className;
        public final boolean isSelected;
        public final List<InspectableNode> children = new ArrayList<>();

        public InspectableNode(String viewId, String contentDescription, String text, String className, boolean isSelected) {
            this.viewId = viewId;
            this.contentDescription = contentDescription;
            this.text = text;
            this.className = className;
            this.isSelected = isSelected;
        }

        public void addChild(InspectableNode child) {
            if (child != null) {
                children.add(child);
            }
        }
    }

    public static class MatchResult {
        public final boolean isBlocked;
        public final String matchedPattern;

        public MatchResult(boolean isBlocked, String matchedPattern) {
            this.isBlocked = isBlocked;
            this.matchedPattern = matchedPattern;
        }

        public static MatchResult pass() {
            return new MatchResult(false, null);
        }

        public static MatchResult block(String pattern) {
            return new MatchResult(true, pattern);
        }
    }

    public interface InspectorCallback {
        void onNodeInspected(String log);
    }

    /**
     * Fast class-name check for AccessibilityEvent.getClassName() before touching the node tree.
     */
    public static MatchResult checkEventClassName(String packageName, CharSequence className) {
        if (packageName == null || className == null) return MatchResult.pass();
        String cls = className.toString().toLowerCase(Locale.US);

        if ("com.whatsapp".equals(packageName) || "com.whatsapp.w4b".equals(packageName)) {
            if (cls.contains("statusplaybackactivity") || cls.contains("statusplayback")) {
                return MatchResult.block("Activity: " + className);
            }
        } else if ("com.instagram.android".equals(packageName)) {
            if (cls.contains("clipsviewer") || cls.contains("reelsviewer")) {
                return MatchResult.block("Activity: " + className);
            }
        } else if ("com.google.android.youtube".equals(packageName)) {
            if (cls.contains("reelwatchactivity") || cls.contains("shortsactivity")) {
                return MatchResult.block("Activity: " + className);
            }
        }
        return MatchResult.pass();
    }

    /**
     * Pure testable evaluation method on InspectableNode tree.
     * Checks explicit Shorts/Reels/Status signals first so always-present nav chrome
     * (like Instagram's feed_tab or YouTube's watch_while_layout) cannot bypass blocking.
     */
    public static MatchResult evaluateNode(InspectableNode root, RuleModel rule, InspectorCallback inspector) {
        if (root == null || rule == null) {
            return MatchResult.pass();
        }
        return scanInspectableNode(root, rule, 0, inspector);
    }

    private static MatchResult scanInspectableNode(InspectableNode node, RuleModel rule, int depth, InspectorCallback inspector) {
        if (node == null || depth > MAX_SCAN_DEPTH) return MatchResult.pass();

        if (inspector != null) {
            inspector.onNodeInspected(String.format(
                    "d:%d | id:%s | desc:%s | txt:%s | sel:%b",
                    depth, node.viewId, node.contentDescription, node.text, node.isSelected
            ));
        }

        // 1. View ID match
        if (matchesAnyId(node.viewId, rule.getBlockedViewIds())) {
            return MatchResult.block("ViewId: " + node.viewId);
        }

        // 2. Specific player-only content description match (case-insensitive substring/exact)
        if (node.contentDescription != null && !node.contentDescription.trim().isEmpty()) {
            String descLower = node.contentDescription.trim().toLowerCase(Locale.US);
            for (String targetDesc : rule.getBlockedDescriptions()) {
                if (targetDesc != null && !targetDesc.trim().isEmpty()) {
                    String tLower = targetDesc.trim().toLowerCase(Locale.US);
                    if (descLower.equals(tLower) || (tLower.length() >= 10 && descLower.contains(tLower))) {
                        return MatchResult.block("Description: " + node.contentDescription);
                    }
                }
            }
        }

        // 3. Selected navigation tab keyword match (avoids false positives on unselected "Shorts"/"Reels" nav tabs)
        if (node.isSelected) {
            String combined = ((node.contentDescription != null ? node.contentDescription : "") + " " +
                    (node.text != null ? node.text : "")).trim().toLowerCase(Locale.US);
            for (String kw : rule.getBlockedTabKeywords()) {
                if (kw != null && !kw.trim().isEmpty() && combined.contains(kw.trim().toLowerCase(Locale.US))) {
                    return MatchResult.block("Active Tab: " + combined);
                }
            }
        }

        for (InspectableNode child : node.children) {
            MatchResult childResult = scanInspectableNode(child, rule, depth + 1, inspector);
            if (childResult.isBlocked) {
                return childResult;
            }
        }

        return MatchResult.pass();
    }

    /**
     * Backward-compatible overload.
     */
    public static MatchResult evaluateAccessibilityNode(AccessibilityNodeInfo root, RuleModel rule, InspectorCallback inspector) {
        return evaluateAccessibilityNode(root, rule != null ? rule.getPackageName() : null, rule, inspector);
    }

    /**
     * High-reliability Android AccessibilityNodeInfo evaluation:
     * 1) Fast native findAccessibilityNodeInfosByViewId() lookup at ANY depth (ignores hidden cached fragments)
     * 2) Fallback recursive scan (up to depth 60) for selected tabs, Shorts/Reels descriptions, and dynamic IDs
     */
    public static MatchResult evaluateAccessibilityNode(AccessibilityNodeInfo root,
                                                        String packageName,
                                                        RuleModel rule,
                                                        InspectorCallback inspector) {
        if (root == null || rule == null) {
            return MatchResult.pass();
        }

        // Step 1: Fast native ID lookup (reaches depth 30–50+ in <0.5ms)
        String pkg = (packageName != null && !packageName.isEmpty()) ? packageName : rule.getPackageName();
        if (pkg != null && !pkg.isEmpty()) {
            for (String rawId : rule.getBlockedViewIds()) {
                if (rawId == null || rawId.isEmpty()) continue;
                String fullId = rawId.contains(":id/") ? rawId : (pkg + ":id/" + rawId);
                List<AccessibilityNodeInfo> found = null;
                try {
                    found = root.findAccessibilityNodeInfosByViewId(fullId);
                    if (found != null) {
                        for (AccessibilityNodeInfo node : found) {
                            if (node != null && isNodeActuallyVisibleOnScreen(node)) {
                                if (inspector != null) {
                                    inspector.onNodeInspected("HIT-BY-ID: " + fullId);
                                }
                                return MatchResult.block("VisibleViewId: " + rawId);
                            }
                        }
                    }
                } catch (Exception ignored) {
                } finally {
                    recycleList(found);
                }
            }

            // Step 2: Check known tab IDs directly for selected state (e.g. Instagram clips_tab)
            if ("com.instagram.android".equals(pkg)) {
                if (isViewIdSelectedAndVisible(root, "com.instagram.android:id/clips_tab")) {
                    return MatchResult.block("SelectedTab: clips_tab");
                }
            }
        }

        // Step 3: Deep recursive scan for selected tab labels & Shorts/Reels-only accessibility text
        return scanAccessibilityNode(root, pkg, rule, 0, inspector);
    }

    private static boolean isViewIdSelectedAndVisible(AccessibilityNodeInfo root, String fullId) {
        List<AccessibilityNodeInfo> found = null;
        try {
            found = root.findAccessibilityNodeInfosByViewId(fullId);
            if (found != null) {
                for (AccessibilityNodeInfo node : found) {
                    if (node != null && node.isVisibleToUser() && node.isSelected()) {
                        return true;
                    }
                }
            }
        } catch (Exception ignored) {
        } finally {
            recycleList(found);
        }
        return false;
    }

    private static boolean isNodeActuallyVisibleOnScreen(AccessibilityNodeInfo node) {
        if (!node.isVisibleToUser()) return false;
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        // Ignore 0x0 hidden cached fragments while still matching thin player bars (e.g. reel_progress_bar)
        return bounds.width() >= MIN_VISIBLE_WIDTH_PX && bounds.height() >= MIN_VISIBLE_HEIGHT_PX;
    }

    private static MatchResult scanAccessibilityNode(AccessibilityNodeInfo node,
                                                     String pkg,
                                                     RuleModel rule,
                                                     int depth,
                                                     InspectorCallback inspector) {
        if (node == null || depth > MAX_SCAN_DEPTH) return MatchResult.pass();

        if (!node.isVisibleToUser()) {
            return MatchResult.pass();
        }

        String viewId = node.getViewIdResourceName();
        CharSequence descSeq = node.getContentDescription();
        String desc = descSeq != null ? descSeq.toString().trim() : null;
        CharSequence txtSeq = node.getText();
        String text = txtSeq != null ? txtSeq.toString().trim() : null;
        boolean isSelected = node.isSelected();

        if (inspector != null) {
            inspector.onNodeInspected(String.format(
                    "d:%d | id:%s | desc:%s | txt:%s | sel:%b",
                    depth, viewId, desc, text, isSelected
            ));
        }

        // Dynamic view ID check (catches obfuscated/suffixed Shorts/Reels/Status IDs)
        if (viewId != null && !viewId.isEmpty()) {
            if (matchesAnyId(viewId, rule.getBlockedViewIds()) && isNodeActuallyVisibleOnScreen(node)) {
                return MatchResult.block("ViewId: " + viewId);
            }
            String idLower = viewId.toLowerCase(Locale.US);
            if (("com.google.android.youtube".equals(pkg)
                    && (idLower.contains(":id/reel_player") || idLower.contains(":id/reel_recycler") || idLower.contains(":id/shorts_player")))
                    || ("com.instagram.android".equals(pkg)
                    && (idLower.contains(":id/clips_viewer") || idLower.contains(":id/clips_video_container") || idLower.contains(":id/reel_viewer_root")))) {
                if (isNodeActuallyVisibleOnScreen(node)) {
                    return MatchResult.block("DynamicViewId: " + viewId);
                }
            }
        }

        // Unambiguous player-only description match
        if (desc != null && !desc.isEmpty()) {
            String descLower = desc.toLowerCase(Locale.US);
            for (String targetDesc : rule.getBlockedDescriptions()) {
                if (targetDesc != null && !targetDesc.trim().isEmpty()) {
                    String tLower = targetDesc.trim().toLowerCase(Locale.US);
                    if (descLower.equals(tLower) || (tLower.length() >= 10 && descLower.contains(tLower))) {
                        return MatchResult.block("Description: " + desc);
                    }
                }
            }
        }

        // Selected tab keyword match (checks both exact description and text)
        if (isSelected) {
            String combined = ((desc != null ? desc : "") + " " + (text != null ? text : "")).trim().toLowerCase(Locale.US);
            for (String kw : rule.getBlockedTabKeywords()) {
                if (kw != null && !kw.trim().isEmpty() && combined.contains(kw.trim().toLowerCase(Locale.US))) {
                    return MatchResult.block("Active Tab: " + combined);
                }
            }
        }

        // Catch selected YouTube Shorts / Instagram Reels nav button when selection is on the parent tab container
        if ("com.google.android.youtube".equals(pkg) && isSelected && desc != null && desc.toLowerCase(Locale.US).startsWith("shorts")) {
            return MatchResult.block("SelectedShortsTab: " + desc);
        }
        if ("com.instagram.android".equals(pkg) && isSelected && desc != null && desc.toLowerCase(Locale.US).startsWith("reels")) {
            return MatchResult.block("SelectedReelsTab: " + desc);
        }

        int count = node.getChildCount();
        for (int i = 0; i < count; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                try {
                    MatchResult res = scanAccessibilityNode(child, pkg, rule, depth + 1, inspector);
                    if (res.isBlocked) {
                        return res;
                    }
                } finally {
                    child.recycle();
                }
            }
        }

        return MatchResult.pass();
    }

    private static void recycleList(List<AccessibilityNodeInfo> list) {
        if (list == null) return;
        for (AccessibilityNodeInfo node : list) {
            if (node != null) {
                try {
                    node.recycle();
                } catch (Exception ignored) {}
            }
        }
    }

    public static boolean matchesAnyId(String fullViewId, Set<String> targetIds) {
        if (fullViewId == null || fullViewId.isEmpty() || targetIds == null) {
            return false;
        }
        if (targetIds.contains(fullViewId)) {
            return true;
        }

        int colon = fullViewId.indexOf(":id/");
        String shortId = colon != -1 ? fullViewId.substring(colon + 4) : fullViewId;
        return targetIds.contains(shortId);
    }

    /**
     * Collects a lightweight content fingerprint from visible text nodes inside a Short/Reel
     * player (skipping pure numbers/counters) so swiping to a new clip can be detected reliably.
     */
    public static String extractClipFingerprint(AccessibilityNodeInfo root) {
        if (root == null) return "";
        StringBuilder sb = new StringBuilder();
        collectFingerprintTokens(root, sb, 0);
        return ShortsReelCounterEngine.normalizeFingerprintText(sb.toString());
    }

    private static void collectFingerprintTokens(AccessibilityNodeInfo node, StringBuilder sb, int depth) {
        if (node == null || depth > 28 || sb.length() >= 180) return;
        if (!node.isVisibleToUser()) return;

        CharSequence txt = node.getText();
        if (txt != null && txt.length() >= 3) {
            String s = txt.toString().trim();
            if (isUsefulClipToken(s)) {
                sb.append(s).append(' ');
            }
        }

        if (sb.length() >= 180) return;
        int count = node.getChildCount();
        for (int i = 0; i < count; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                try {
                    collectFingerprintTokens(child, sb, depth + 1);
                } finally {
                    child.recycle();
                }
            }
        }
    }

    private static boolean isUsefulClipToken(String s) {
        if (s == null || s.length() < 3) return false;
        String lower = s.toLowerCase(Locale.US);
        // Skip common static UI chrome labels
        if (lower.equals("shorts") || lower.equals("reels") || lower.equals("subscribe")
                || lower.equals("follow") || lower.equals("following") || lower.equals("like")
                || lower.equals("dislike") || lower.equals("comment") || lower.equals("comments")
                || lower.equals("share") || lower.equals("remix") || lower.equals("home")
                || lower.equals("subscriptions") || lower.equals("you") || lower.equals("search")
                || lower.equals("more") || lower.equals("send")) {
            return false;
        }
        // Require at least 3 alphabetic characters (filters out "12.4K", "1,234", "0:42", etc.)
        int letters = 0;
        for (int i = 0; i < s.length(); i++) {
            if (Character.isLetter(s.charAt(i))) letters++;
        }
        return letters >= 3;
    }
}

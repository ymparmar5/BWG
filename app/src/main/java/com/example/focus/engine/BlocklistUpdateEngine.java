package com.example.focus.engine;

import com.example.focus.data.FocusPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Lightweight, additive, integrity-verified blocklist rule pack updater.
 * - Accepts ONLY HTTPS remote feeds (or local JSON rule packs imported via SAF)
 * - Validates domain syntax, entry cap, version monotonicity, and optional SHA-256 checksum
 * - Merges ADDITIVELY on top of the built-in 18+ rules (never weakens built-in protection)
 *
 * Expected JSON format:
 * {
 *   "version": 3,
 *   "updatedAt": 1766640000000,
 *   "domains": ["example-adult.com", "mirror-site.net"],
 *   "sha256": "<optional lowercase hex SHA-256 of sorted newline-joined domains>"
 * }
 */
public class BlocklistUpdateEngine {

    public static final int MAX_ENTRIES_PER_PACK = 50_000;
    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS = 15_000;
    private static final int MAX_PAYLOAD_BYTES = 4 * 1024 * 1024;

    private static final Pattern VALID_DOMAIN = Pattern.compile(
            "^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)+$"
    );

    public static class RulePack {
        public final int version;
        public final long updatedAt;
        public final Set<String> domains;
        public final String sha256;

        public RulePack(int version, long updatedAt, Set<String> domains, String sha256) {
            this.version = version;
            this.updatedAt = updatedAt;
            this.domains = domains;
            this.sha256 = sha256 != null ? sha256.trim().toLowerCase(Locale.US) : "";
        }
    }

    public static class UpdateResult {
        public final boolean success;
        public final int newVersion;
        public final int addedCount;
        public final int totalDynamicCount;
        public final String message;

        public UpdateResult(boolean success, int newVersion, int addedCount, int totalDynamicCount, String message) {
            this.success = success;
            this.newVersion = newVersion;
            this.addedCount = addedCount;
            this.totalDynamicCount = totalDynamicCount;
            this.message = message;
        }
    }

    public static String sanitizeDomain(String raw) {
        if (raw == null) return null;
        String d = raw.trim().toLowerCase(Locale.US);
        if (d.startsWith("https://")) d = d.substring(8);
        else if (d.startsWith("http://")) d = d.substring(7);
        int slash = d.indexOf('/');
        if (slash != -1) d = d.substring(0, slash);
        int q = d.indexOf('?');
        if (q != -1) d = d.substring(0, q);
        if (d.startsWith("www.")) d = d.substring(4);
        if (d.isEmpty() || d.length() > 253) return null;
        return VALID_DOMAIN.matcher(d).matches() ? d : null;
    }

    public static String computeCanonicalSha256(Set<String> domains) throws Exception {
        List<String> sorted = new ArrayList<>(domains);
        Collections.sort(sorted);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < sorted.size(); i++) {
            if (i > 0) sb.append('\n');
            sb.append(sorted.get(i));
        }
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] digest = md.digest(sb.toString().getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder();
        for (byte b : digest) {
            hex.append(String.format(Locale.US, "%02x", b));
        }
        return hex.toString();
    }

    public static RulePack parseAndVerify(String json, String pinnedSha256) throws Exception {
        if (json == null || json.trim().isEmpty()) {
            throw new JSONException("Rule pack is empty");
        }
        JSONObject obj = new JSONObject(json);
        int version = obj.optInt("version", 0);
        if (version <= 0) {
            throw new JSONException("Rule pack requires a positive integer version");
        }
        long updatedAt = obj.optLong("updatedAt", System.currentTimeMillis());
        JSONArray arr = obj.optJSONArray("domains");
        if (arr == null || arr.length() == 0) {
            throw new JSONException("Rule pack contains no domains");
        }
        if (arr.length() > MAX_ENTRIES_PER_PACK) {
            throw new JSONException("Rule pack exceeds max allowed entries (" + MAX_ENTRIES_PER_PACK + ")");
        }

        Set<String> cleanDomains = new LinkedHashSet<>();
        for (int i = 0; i < arr.length(); i++) {
            String clean = sanitizeDomain(arr.optString(i, ""));
            if (clean != null) {
                cleanDomains.add(clean);
            }
        }
        if (cleanDomains.isEmpty()) {
            throw new JSONException("No valid domains found in rule pack");
        }

        String declaredSha = obj.optString("sha256", "").trim().toLowerCase(Locale.US);
        String expectedSha = (pinnedSha256 != null && !pinnedSha256.trim().isEmpty())
                ? pinnedSha256.trim().toLowerCase(Locale.US)
                : declaredSha;

        String computedSha = computeCanonicalSha256(cleanDomains);
        if (!expectedSha.isEmpty() && !expectedSha.equals(computedSha)) {
            throw new SecurityException("Rule pack SHA-256 verification failed");
        }

        return new RulePack(version, updatedAt, cleanDomains, computedSha);
    }

    public static UpdateResult applyRulePackJson(FocusPreferences prefs, String json, String pinnedSha256) {
        try {
            int currentVersion = prefs.getDynamicBlocklistVersion();
            RulePack pack = parseAndVerify(json, pinnedSha256);

            if (pack.version < currentVersion) {
                return new UpdateResult(false, currentVersion, 0,
                        prefs.getDynamicBlocklistDomains().size(),
                        "Rejected older rule pack (v" + pack.version + " < v" + currentVersion + ")");
            }

            Set<String> merged = prefs.getDynamicBlocklistDomains();
            int before = merged.size();
            merged.addAll(pack.domains);
            int added = merged.size() - before;

            prefs.setDynamicBlocklist(pack.version, pack.updatedAt, merged);
            return new UpdateResult(true, pack.version, added, merged.size(),
                    "Updated to v" + pack.version + " (+" + added + " new, " + merged.size() + " total)");
        } catch (Exception e) {
            return new UpdateResult(false, prefs.getDynamicBlocklistVersion(), 0,
                    prefs.getDynamicBlocklistDomains().size(),
                    "Rule update failed: " + e.getMessage());
        }
    }

    public static String fetchHttpsText(String urlString) throws Exception {
        if (urlString == null || !urlString.trim().toLowerCase(Locale.US).startsWith("https://")) {
            throw new SecurityException("Only HTTPS rule pack URLs are allowed");
        }
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlString.trim());
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setRequestMethod("GET");
            conn.setInstanceFollowRedirects(true);
            int code = conn.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                throw new Exception("HTTP " + code);
            }
            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                char[] buf = new char[4096];
                int total = 0;
                int n;
                while ((n = reader.read(buf)) != -1) {
                    total += n;
                    if (total > MAX_PAYLOAD_BYTES) {
                        throw new Exception("Rule pack exceeds 4 MB limit");
                    }
                    sb.append(buf, 0, n);
                }
            }
            return sb.toString();
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}

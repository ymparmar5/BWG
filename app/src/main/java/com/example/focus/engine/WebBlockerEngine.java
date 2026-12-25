package com.example.focus.engine;

import android.view.accessibility.AccessibilityNodeInfo;

import java.net.URLDecoder;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Always-on 18+ adult site, explicit image/GIF search, dating/hookup, and gambling blocker.
 * Uses:
 *   1) Expanded browser + in-app WebView host coverage
 *   2) Adult-only TLD blocking (.xxx, .porn, .sex, .adult)
 *   3) Exact/subdomain matching against a broad built-in adult/gambling domain list
 *   4) Word-boundary keyword & search-query matching (avoids false positives like
 *      "essex", "sussex", "unisex", "foodporn", "earthporn")
 *   5) Additive user-supplied custom blocked domains/keywords
 */
public class WebBlockerEngine {

    // Supported standalone browsers
    public static final Set<String> BROWSER_PACKAGES = new HashSet<>(Arrays.asList(
            "com.android.chrome",
            "com.chrome.beta",
            "com.chrome.canary",
            "com.chrome.dev",
            "org.mozilla.firefox",
            "org.mozilla.firefox_beta",
            "org.mozilla.fenix",
            "org.mozilla.focus",
            "com.microsoft.emmx",
            "com.brave.browser",
            "com.opera.browser",
            "com.opera.mini.native",
            "com.opera.gx",
            "com.opera.touch",
            "com.sec.android.app.sbrowser",
            "com.duckduckgo.mobile.android",
            "com.vivaldi.browser",
            "com.kiwibrowser.browser",
            "com.UCMobile.intl",
            "com.uc.browser.en",
            "com.mi.globalbrowser",
            "com.jio.web",
            "com.yandex.browser",
            "com.aloha.browser",
            "com.transsion.phoenix",
            "mark.via.gp",
            "org.torproject.torbrowser"
    ));

    // Apps that open embedded WebViews / in-app browsers / web search
    public static final Set<String> IN_APP_BROWSER_HOSTS = new HashSet<>(Arrays.asList(
            "com.google.android.googlequicksearchbox",
            "com.reddit.frontpage",
            "com.twitter.android",
            "org.telegram.messenger",
            "org.telegram.messenger.web",
            "com.instagram.android",
            "com.facebook.katana"
    ));

    // Known URL/search bar resource ID substrings across browsers & Chrome Custom Tabs
    private static final String[] URL_BAR_ID_SUBSTRINGS = {
            "url_bar",
            "search_box_text",
            "search_plate",
            "location_bar_edit_text",
            "mozac_browser_toolbar_url_view",
            "url_field",
            "toolbar_url",
            "address_bar",
            "omnibox",
            "custom_tab_url",
            "url_text",
            "browser_url",
            "title_url_bar"
    };

    // Adult-only top-level domains
    private static final String[] BLOCKED_TLDS = {
            ".xxx", ".porn", ".sex", ".adult"
    };

    // Known adult video, image, GIF, cam, hentai, OnlyFans-style, hookup, and gambling domains
    private static final Set<String> BLOCKED_DOMAINS = new HashSet<>(Arrays.asList(
            // Major adult video tubes
            "pornhub.com", "pornhubpremium.com", "xvideos.com", "xvideos2.com", "xvideos3.com",
            "xnxx.com", "xnxx2.com", "xnxx3.com", "xhamster.com", "xhamster.desi", "xhamsterlive.com",
            "redtube.com", "youporn.com", "tube8.com", "spankbang.com", "eporner.com",
            "txxx.com", "hclips.com", "vporn.com", "upornia.com", "gotporn.com",
            "beeg.com", "tnaflix.com", "drtuber.com", "keezmovies.com", "nuvid.com",
            "empflix.com", "porntrex.com", "hqporner.com", "motherless.com", "daftsex.com",
            "brazzers.com", "realitykings.com", "bangbros.com", "naughtyamerica.com",
            "mofos.com", "blacked.com", "vixen.com", "tushy.com", "deeper.com",
            "sex.com", "porn.com", "pornone.com", "pornzog.com", "fapello.com",
            "coomer.su", "coomer.party", "kemono.su", "kemono.party",

            // Live cam & creator adult sites
            "onlyfans.com", "fansly.com", "manyvids.com", "camsoda.com", "cam4.com",
            "chaturbate.com", "stripchat.com", "bongacams.com", "livejasmin.com",
            "myfreecams.com", "flirt4free.com", "camwhores.tv", "imlive.com",

            // Adult images, GIFs, boorus & hentai
            "rule34.xxx", "rule34.paheal.net", "e621.net", "gelbooru.com", "danbooru.donmai.us",
            "nhentai.net", "hanime.tv", "hentaihaven.xxx", "hentaihaven.org", "fakku.net",
            "e-hentai.org", "exhentai.org", "hitomi.la", "tsumino.com", "luscious.net",
            "pornpics.com", "imagefap.com", "sex.com", "redgifs.com", "scrolller.com",
            "porngif.com", "porngifs.com", "sexgifs.com", "adultgifs.com", "erome.com",
            "literotica.com", "asstr.org",

            // Adult dating / hookups / escorts
            "ashleymadison.com", "adultfriendfinder.com", "fling.com", "benaughty.com",
            "seeking.com", "escortdirectory.com", "skipthegames.com", "megapersonals.eu",

            // Gambling & betting
            "bet365.com", "1xbet.com", "stake.com", "draftkings.com", "fanduel.com",
            "betway.com", "bwin.com", "888casino.com", "pokerstars.com", "roobet.com",
            "bc.game", "parimatch.com", "melbet.com", "betfair.com"
    ));

    // Word-boundary explicit adult / porn / image / GIF / gambling regex terms
    private static final String[] ADULT_TERMS = {
            "porn", "porno", "pornhub", "pornsite", "porngif", "porngifs", "pornpic", "pornpics",
            "pornvideo", "pornstar", "xxx", "xvideos", "xnxx", "xhamster", "redtube", "youporn",
            "spankbang", "eporner", "brazzers", "bangbros", "naughtyamerica", "hentai", "nhentai",
            "hanime", "rule34", "e621", "gelbooru", "redgifs", "erome", "imagefap", "fapello",
            "onlyfans", "fansly", "manyvids", "chaturbate", "stripchat", "cam4", "camsoda",
            "bongacams", "livejasmin", "myfreecams", "camgirl", "camgirls", "camshow",
            "nsfw", "nude", "nudes", "nudity", "naked", "erotic", "erotica", "sex", "sexy",
            "sexgif", "sexgifs", "sexvideo", "sexvideos", "sexchat", "sexcam", "blowjob",
            "handjob", "boobs", "boobies", "tits", "pussy", "cock", "dick", "milf", "bdsm",
            "fetish", "threesome", "gangbang", "creampie", "cumshot", "masturbate",
            "masturbating", "masturbation", "orgasm",
            "dildo", "vibrator", "stripper", "adultgif", "adultgifs", "adultvideo", "adultvideos",
            "deepfake porn", "ai nude", "undress ai"
    };

    private static final String[] DATING_TERMS = {
            "hookup", "hookups", "casualdating", "adultdating", "ashleymadison",
            "adultfriendfinder", "escort", "escorts", "onesnightstand", "sugarbaby"
    };

    private static final String[] GAMBLING_TERMS = {
            "casino", "bet365", "1xbet", "gambling", "sportsbook", "poker", "jackpot",
            "betway", "parimatch", "roobet", "slotmachine", "roulette"
    };

    // High-risk explicit phrases (catches "18+ gif", "hot girls pics", "nude images", etc.)
    private static final Pattern EXPLICIT_MEDIA_PATTERN = Pattern.compile(
            "\\b(18plus\\s+(?:video|videos|gif|gifs|image|images|pic|pics|site|sites|content|movie|movies)|"
                    + "(?:nsfw|xxx|nude|naked|porn|sex|erotic|sexy)\\s+(?:gif|gifs|image|images|pic|pics|photo|photos|video|videos|clip|clips|meme|memes|wallpaper|wallpapers)|"
                    + "hot\\s+(?:girls?|women|babe|babes|model|models)\\s+(?:nude|naked|xxx|sex|bikini\\s+nude|gif|gifs)|"
                    + "free\\s+(?:porn|xxx|nude|nudes|cam|cams|sex)|"
                    + "adult\\s+(?:site|sites|video|videos|gif|gifs|image|images|content|dating|chat|cam|cams|movie|movies))\\b",
            Pattern.CASE_INSENSITIVE
    );

    // Canonical alias groups so blocking a main domain blocks mobile/short/mirror domains too
    private static final String[][] DOMAIN_ALIAS_GROUPS = {
            {"instagram.com", "instagr.am", "ig.me"},
            {"facebook.com", "fb.com", "fb.me", "fb.watch", "fb.gg", "messenger.com"},
            {"whatsapp.com", "wa.me", "whatsapp.net"},
            {"youtube.com", "youtu.be"},
            {"x.com", "twitter.com"},
            {"reddit.com", "redd.it"},
            {"tiktok.com", "vm.tiktok.com", "vt.tiktok.com"}
    };

    // Popular distracting websites shown in the quick-select checklist
    public static final String[][] POPULAR_SITES = {
            {"Instagram", "instagram.com"},
            {"Facebook", "facebook.com"},
            {"WhatsApp Web", "whatsapp.com"},
            {"YouTube", "youtube.com"},
            {"X / Twitter", "x.com"},
            {"Reddit", "reddit.com"},
            {"TikTok", "tiktok.com"},
            {"Snapchat", "snapchat.com"},
            {"Netflix", "netflix.com"},
            {"Twitch", "twitch.tv"}
    };

    private static final Pattern DOMAIN_EXTRACT_PATTERN = Pattern.compile(
            "(?:https?://)?(?:www\\.)?([a-z0-9.-]+\\.[a-z]{2,})(?:[:/?#]|$)",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern ADULT_WORD_PATTERN = buildWordPattern(ADULT_TERMS);
    private static final Pattern DATING_WORD_PATTERN = buildWordPattern(DATING_TERMS);
    private static final Pattern GAMBLING_WORD_PATTERN = buildWordPattern(GAMBLING_TERMS);

    private static String lastEvaluatedKey = null;
    private static boolean lastEvaluationResult = false;

    private static Pattern buildWordPattern(String[] terms) {
        StringBuilder sb = new StringBuilder("\\b(?:");
        for (int i = 0; i < terms.length; i++) {
            if (i > 0) sb.append('|');
            sb.append(Pattern.quote(terms[i]));
        }
        sb.append(")\\b");
        return Pattern.compile(sb.toString(), Pattern.CASE_INSENSITIVE);
    }

    public static boolean isBrowserPackage(String packageName) {
        return packageName != null && BROWSER_PACKAGES.contains(packageName);
    }

    public static boolean isInAppBrowserHost(String packageName) {
        return packageName != null && IN_APP_BROWSER_HOSTS.contains(packageName);
    }

    public static boolean shouldInspectForAdultContent(String packageName) {
        return isBrowserPackage(packageName) || isInAppBrowserHost(packageName);
    }

    /**
     * Shallow, fast search for browser address / search bar text (depth <= 8)
     * so battery & CPU impact remains near zero.
     */
    public static String extractBrowserUrl(AccessibilityNodeInfo root) {
        if (root == null) return null;
        return searchUrlInHierarchy(root, 0, 8);
    }

    /**
     * Extracts text from URL/search bars only (used for in-app WebViews and standalone browsers).
     */
    private static String searchUrlInHierarchy(AccessibilityNodeInfo node, int depth, int maxDepth) {
        if (node == null || depth > maxDepth) return null;

        CharSequence resIdSeq = node.getViewIdResourceName();
        if (resIdSeq != null) {
            String resId = resIdSeq.toString().toLowerCase(Locale.US);
            for (String sub : URL_BAR_ID_SUBSTRINGS) {
                if (resId.contains(sub)) {
                    CharSequence text = node.getText();
                    if (text != null && text.length() > 0) {
                        return text.toString().trim().toLowerCase(Locale.US);
                    }
                }
            }
        }

        int childCount = node.getChildCount();
        for (int i = 0; i < childCount; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                String found = searchUrlInHierarchy(child, depth + 1, maxDepth);
                child.recycle();
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    public static String normalizeForMatching(String raw) {
        if (raw == null) return "";
        String decoded = raw.toLowerCase(Locale.US)
                .replace("18%2b", "18plus")
                .replace("18+", "18plus");
        try {
            decoded = URLDecoder.decode(decoded, "UTF-8");
        } catch (Exception ignored) {
            decoded = decoded.replace("%20", " ").replace("%2b", " ");
        }
        // Turn URL separators into spaces so word-boundary matching catches query & slug words cleanly
        return decoded.toLowerCase(Locale.US)
                .replace("18+", "18plus")
                .replace('+', ' ')
                .replace('-', ' ')
                .replace('_', ' ')
                .replace('/', ' ')
                .replace('?', ' ')
                .replace('&', ' ')
                .replace('=', ' ')
                .replace('.', ' ')
                .replaceAll("\\s+", " ")
                .trim();
    }

    public static String extractHost(String rawUrl) {
        if (rawUrl == null || rawUrl.trim().isEmpty()) return null;
        String clean = rawUrl.trim()
                .replace("\u200E", "")
                .replace("\u200F", "")
                .replace("\u202A", "")
                .replace("\u202C", "")
                .toLowerCase(Locale.US);
        Matcher m = DOMAIN_EXTRACT_PATTERN.matcher(clean);
        if (m.find()) {
            String host = m.group(1);
            if (host != null && host.startsWith("www.")) {
                host = host.substring(4);
            }
            return host;
        }
        return null;
    }

    /**
     * Normalizes a user-pasted URL or subdomain into its clean main/canonical domain.
     * Example: "https://m.facebook.com/watch/" -> "facebook.com",
     * "web.whatsapp.com" -> "whatsapp.com", "ig.me" -> "instagram.com".
     */
    public static String normalizeDomainInput(String raw) {
        if (raw == null) return "";
        String clean = raw.trim().toLowerCase(Locale.US);
        if (clean.isEmpty()) return "";

        String host = extractHost(clean);
        String candidate = host != null ? host : clean;
        if (candidate.startsWith("www.")) candidate = candidate.substring(4);

        // Strip common mobile/web prefixes for known alias groups
        for (String[] group : DOMAIN_ALIAS_GROUPS) {
            for (String alias : group) {
                if (candidate.equals(alias) || candidate.endsWith("." + alias)) {
                    return group[0];
                }
            }
        }

        // Strip common standalone prefixes (m., mobile., web.) when user pastes e.g. m.example.com
        if (candidate.startsWith("m.") && candidate.indexOf('.', 2) > 0) {
            candidate = candidate.substring(2);
        } else if (candidate.startsWith("mobile.") && candidate.indexOf('.', 7) > 0) {
            candidate = candidate.substring(7);
        } else if (candidate.startsWith("web.") && candidate.indexOf('.', 4) > 0) {
            candidate = candidate.substring(4);
        }
        return candidate;
    }

    public static Set<String> expandDomainAliases(String domain) {
        Set<String> expanded = new HashSet<>();
        if (domain == null) return expanded;
        String norm = normalizeDomainInput(domain);
        if (norm.isEmpty()) return expanded;
        expanded.add(norm);
        for (String[] group : DOMAIN_ALIAS_GROUPS) {
            for (String alias : group) {
                if (norm.equals(alias) || norm.endsWith("." + alias)) {
                    expanded.addAll(Arrays.asList(group));
                    return expanded;
                }
            }
        }
        return expanded;
    }

    private static boolean hostMatchesDomain(String host, String domain) {
        if (host == null || host.isEmpty() || domain == null || domain.isEmpty()) return false;
        return host.equals(domain) || host.endsWith("." + domain);
    }

    /**
     * Checks whether a browser URL/address bar string matches any user-selected blocked site.
     * Blocking a main domain (e.g. instagram.com, facebook.com, whatsapp.com) blocks all
     * subdomains (www, m, mbasic, web, l, api, chat) and short/mirror domains (ig.me, fb.watch, wa.me).
     */
    public static String getMatchedUserBlockedSite(String rawUrl, Set<String> userBlockedSites) {
        if (rawUrl == null || rawUrl.trim().isEmpty() || userBlockedSites == null || userBlockedSites.isEmpty()) {
            return null;
        }
        String clean = rawUrl.trim().toLowerCase(Locale.US);
        String host = extractHost(clean);
        String normalized = normalizeForMatching(clean);

        for (String entry : userBlockedSites) {
            if (entry == null) continue;
            String trimmed = entry.trim().toLowerCase(Locale.US);
            if (trimmed.isEmpty()) continue;

            if (trimmed.contains(".")) {
                String canonical = normalizeDomainInput(trimmed);
                Set<String> aliases = expandDomainAliases(canonical);
                for (String alias : aliases) {
                    if (hostMatchesDomain(host, alias)) {
                        return canonical;
                    }
                    // Fallback when URL bar shows a bare/partial domain or redirect path without clean host extraction
                    Pattern boundaryDomain = Pattern.compile(
                            "(?:^|[^a-z0-9-])" + Pattern.quote(alias) + "(?:[^a-z0-9-]|$)",
                            Pattern.CASE_INSENSITIVE
                    );
                    if (boundaryDomain.matcher(clean).find()) {
                        return canonical;
                    }
                }
            } else {
                Pattern customWord = Pattern.compile("\\b" + Pattern.quote(trimmed) + "\\b", Pattern.CASE_INSENSITIVE);
                if (customWord.matcher(normalized).find()) {
                    return trimmed;
                }
            }
        }
        return null;
    }

    public static boolean isUserBlockedSite(String rawUrl, Set<String> userBlockedSites) {
        return getMatchedUserBlockedSite(rawUrl, userBlockedSites) != null;
    }

    public static boolean shouldInspectForUserBlockedSites(String packageName) {
        return isBrowserPackage(packageName) || "com.google.android.googlequicksearchbox".equals(packageName);
    }

    private static boolean matchesBlockedDomain(String host, Set<String> domainSet) {
        if (host == null || host.isEmpty() || domainSet == null || domainSet.isEmpty()) {
            return false;
        }
        for (String domain : domainSet) {
            if (domain == null) continue;
            String d = domain.trim().toLowerCase(Locale.US);
            if (d.startsWith("www.")) d = d.substring(4);
            if (d.isEmpty()) continue;
            if (hostMatchesDomain(host, d)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isBlockedUrl(String url) {
        return isBlockedUrl(url, null);
    }

    public static synchronized boolean isBlockedUrl(String url, Set<String> customEntries) {
        if (url == null || url.trim().isEmpty()) return false;
        String clean = url.trim().toLowerCase(Locale.US);
        String cacheKey = (customEntries == null || customEntries.isEmpty())
                ? clean
                : clean + "|" + customEntries.hashCode();
        if (cacheKey.equals(lastEvaluatedKey)) {
            return lastEvaluationResult;
        }

        boolean blocked = evaluateBlocked(clean, customEntries);
        lastEvaluatedKey = cacheKey;
        lastEvaluationResult = blocked;
        return blocked;
    }

    private static boolean evaluateBlocked(String cleanUrl, Set<String> customEntries) {
        String host = extractHost(cleanUrl);

        // 1. Adult-only TLDs (.xxx, .porn, .sex, .adult)
        if (host != null) {
            for (String tld : BLOCKED_TLDS) {
                if (host.endsWith(tld)) {
                    return true;
                }
            }
            // 2. Built-in adult/cam/hentai/hookup/gambling domain list (exact or subdomain)
            if (matchesBlockedDomain(host, BLOCKED_DOMAINS)) {
                return true;
            }
        }

        // 3. Explicit media phrases (e.g., "18+ gif", "nude images", "porn video")
        String normalized = normalizeForMatching(cleanUrl);
        if (EXPLICIT_MEDIA_PATTERN.matcher(normalized).find()) {
            return true;
        }

        // 4. Word-boundary keyword matching (prevents false positives on "essex", "unisex", "foodporn")
        if (ADULT_WORD_PATTERN.matcher(normalized).find()
                || DATING_WORD_PATTERN.matcher(normalized).find()
                || GAMBLING_WORD_PATTERN.matcher(normalized).find()) {
            return true;
        }

        // 5. Additive custom user-blocked domains/keywords (with canonical alias matching)
        if (customEntries != null && !customEntries.isEmpty()) {
            if (getMatchedUserBlockedSite(cleanUrl, customEntries) != null) {
                return true;
            }
        }

        return false;
    }

    public static String getMatchedCategory(String url) {
        return getMatchedCategory(url, null);
    }

    public static String getMatchedCategory(String url, Set<String> customEntries) {
        if (url == null || url.trim().isEmpty()) return "Adult & Misleading Content";
        String clean = url.trim().toLowerCase(Locale.US);
        String host = extractHost(clean);
        String normalized = normalizeForMatching(clean);

        if (GAMBLING_WORD_PATTERN.matcher(normalized).find()
                || (host != null && (host.contains("bet365") || host.contains("1xbet")
                || host.contains("stake.com") || host.contains("casino")
                || host.contains("pokerstars") || host.contains("draftkings")
                || host.contains("fanduel") || host.contains("betway")))) {
            return "Gambling & Misleading Ads";
        }

        if (DATING_WORD_PATTERN.matcher(normalized).find()
                || (host != null && (host.contains("ashleymadison") || host.contains("adultfriendfinder")
                || host.contains("megapersonals") || host.contains("skipthegames")))) {
            return "Adult Dating & Hookups";
        }

        if (EXPLICIT_MEDIA_PATTERN.matcher(normalized).find()
                || normalized.contains("gif") || normalized.contains("image") || normalized.contains("pic")) {
            if (ADULT_WORD_PATTERN.matcher(normalized).find() || EXPLICIT_MEDIA_PATTERN.matcher(normalized).find()) {
                return "Adult Images / GIFs";
            }
        }

        if (ADULT_WORD_PATTERN.matcher(normalized).find()
                || (host != null && matchesBlockedDomain(host, BLOCKED_DOMAINS))) {
            return "Adult Content";
        }

        if (host != null) {
            for (String tld : BLOCKED_TLDS) {
                if (host.endsWith(tld)) {
                    return "Adult Content";
                }
            }
        }

        if (customEntries != null && !customEntries.isEmpty()) {
            return "Custom Blocked Site";
        }

        return "Adult Content";
    }
}

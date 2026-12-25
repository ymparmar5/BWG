package com.example.focus;

import com.example.focus.engine.WebBlockerEngine;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WebBlockerEngineTest {

    @Test
    public void testBrowserPackageRecognition() {
        assertTrue(WebBlockerEngine.isBrowserPackage("com.android.chrome"));
        assertTrue(WebBlockerEngine.isBrowserPackage("org.mozilla.firefox"));
        assertTrue(WebBlockerEngine.isBrowserPackage("com.brave.browser"));
        assertTrue(WebBlockerEngine.isBrowserPackage("com.sec.android.app.sbrowser"));
        assertTrue(WebBlockerEngine.isBrowserPackage("com.vivaldi.browser"));
        assertTrue(WebBlockerEngine.isBrowserPackage("org.torproject.torbrowser"));

        assertTrue(WebBlockerEngine.isInAppBrowserHost("com.google.android.googlequicksearchbox"));
        assertTrue(WebBlockerEngine.isInAppBrowserHost("org.telegram.messenger"));
        assertTrue(WebBlockerEngine.shouldInspectForAdultContent("com.reddit.frontpage"));

        assertFalse(WebBlockerEngine.isBrowserPackage("com.google.android.youtube"));
        assertFalse(WebBlockerEngine.isBrowserPackage("com.whatsapp"));
        assertFalse(WebBlockerEngine.shouldInspectForAdultContent("com.whatsapp"));
        assertFalse(WebBlockerEngine.isBrowserPackage(null));
    }

    @Test
    public void testBlockedUrlsAndKeywords() {
        // Adult domains & TLDs
        assertTrue(WebBlockerEngine.isBlockedUrl("https://www.pornhub.com/video/123"));
        assertTrue(WebBlockerEngine.isBlockedUrl("https://m.xvideos.com/video/99"));
        assertTrue(WebBlockerEngine.isBlockedUrl("https://xxx-adult-site.org"));
        assertTrue(WebBlockerEngine.isBlockedUrl("https://xnxx.com"));
        assertTrue(WebBlockerEngine.isBlockedUrl("https://onlyfans.com/profile"));
        assertTrue(WebBlockerEngine.isBlockedUrl("https://brazzers.com"));
        assertTrue(WebBlockerEngine.isBlockedUrl("https://anything.xxx"));
        assertTrue(WebBlockerEngine.isBlockedUrl("https://sub.example.adult/page"));
        assertTrue(WebBlockerEngine.isBlockedUrl("https://redgifs.com/watch/abc"));

        // Adult image / GIF & URL-encoded searches
        assertTrue(WebBlockerEngine.isBlockedUrl("https://www.google.com/search?q=hot+nude+gif"));
        assertTrue(WebBlockerEngine.isBlockedUrl("https://www.google.com/search?q=18%2B+gif"));
        assertTrue(WebBlockerEngine.isBlockedUrl("https://www.bing.com/images/search?q=xxx%20images"));
        assertTrue(WebBlockerEngine.isBlockedUrl("18+ videos"));
        assertTrue(WebBlockerEngine.isBlockedUrl("nsfw gif"));
        assertTrue(WebBlockerEngine.isBlockedUrl("porngifs"));

        // Misleading ads / gambling
        assertTrue(WebBlockerEngine.isBlockedUrl("https://bet365.com/live"));
        assertTrue(WebBlockerEngine.isBlockedUrl("https://casino-jackpot-winner.net"));
        assertTrue(WebBlockerEngine.isBlockedUrl("https://1xbet.com"));

        // Adult dating / hookup
        assertTrue(WebBlockerEngine.isBlockedUrl("https://hookup-tonight.com"));
        assertTrue(WebBlockerEngine.isBlockedUrl("https://ashleymadison.com"));

        // Normal websites & false-positive prevention
        assertFalse(WebBlockerEngine.isBlockedUrl("https://en.wikipedia.org/wiki/Android"));
        assertFalse(WebBlockerEngine.isBlockedUrl("https://en.wikipedia.org/wiki/Essex"));
        assertFalse(WebBlockerEngine.isBlockedUrl("https://unisex-salon.example.org"));
        assertFalse(WebBlockerEngine.isBlockedUrl("https://www.reddit.com/r/foodporn"));
        assertFalse(WebBlockerEngine.isBlockedUrl("https://github.com/ymparmar5/BWG"));
        assertFalse(WebBlockerEngine.isBlockedUrl("https://developer.android.com"));
        assertFalse(WebBlockerEngine.isBlockedUrl("https://google.com/search?q=weather"));
    }

    @Test
    public void testCustomBlockedEntries() {
        Set<String> custom = new HashSet<>(Arrays.asList("badexample.net", "distractterm"));
        assertTrue(WebBlockerEngine.isBlockedUrl("https://sub.badexample.net/feed", custom));
        assertTrue(WebBlockerEngine.isBlockedUrl("https://google.com/search?q=distractterm", custom));
        assertEquals("Custom Blocked Site", WebBlockerEngine.getMatchedCategory("https://badexample.net", custom));
        assertFalse(WebBlockerEngine.isBlockedUrl("https://example.org", custom));
    }

    @Test
    public void testMainDomainAliasesForSocialSites() {
        assertEquals("instagram.com", WebBlockerEngine.normalizeDomainInput("https://www.instagram.com/reels/123/"));
        assertEquals("instagram.com", WebBlockerEngine.normalizeDomainInput("ig.me"));
        assertEquals("facebook.com", WebBlockerEngine.normalizeDomainInput("https://mbasic.facebook.com/home.php"));
        assertEquals("facebook.com", WebBlockerEngine.normalizeDomainInput("fb.watch"));
        assertEquals("whatsapp.com", WebBlockerEngine.normalizeDomainInput("https://web.whatsapp.com/"));
        assertEquals("whatsapp.com", WebBlockerEngine.normalizeDomainInput("wa.me"));

        Set<String> blocked = new HashSet<>(Arrays.asList("instagram.com", "facebook.com", "whatsapp.com"));
        assertEquals("instagram.com", WebBlockerEngine.getMatchedUserBlockedSite("https://m.instagram.com/reels/", blocked));
        assertEquals("instagram.com", WebBlockerEngine.getMatchedUserBlockedSite("instagr.am/p/abc", blocked));
        assertEquals("instagram.com", WebBlockerEngine.getMatchedUserBlockedSite("https://ig.me/u/test", blocked));
        assertEquals("facebook.com", WebBlockerEngine.getMatchedUserBlockedSite("https://m.facebook.com/watch", blocked));
        assertEquals("facebook.com", WebBlockerEngine.getMatchedUserBlockedSite("https://fb.watch/xyz", blocked));
        assertEquals("facebook.com", WebBlockerEngine.getMatchedUserBlockedSite("https://www.messenger.com/t/1", blocked));
        assertEquals("whatsapp.com", WebBlockerEngine.getMatchedUserBlockedSite("https://web.whatsapp.com/", blocked));
        assertEquals("whatsapp.com", WebBlockerEngine.getMatchedUserBlockedSite("https://wa.me/919999999999", blocked));
        assertEquals("whatsapp.com", WebBlockerEngine.getMatchedUserBlockedSite("chat.whatsapp.com/invite", blocked));

        // Must NOT false-positive on unrelated domains containing the word
        assertFalse(WebBlockerEngine.isUserBlockedSite("https://notinstagram.com/about", blocked));
        assertFalse(WebBlockerEngine.isUserBlockedSite("https://myfacebooknotes.org", blocked));
        assertFalse(WebBlockerEngine.isUserBlockedSite("https://developer.android.com", blocked));
    }

    @Test
    public void testCategorization() {
        assertEquals("Gambling & Misleading Ads", WebBlockerEngine.getMatchedCategory("https://bet365.com"));
        assertEquals("Adult Dating & Hookups", WebBlockerEngine.getMatchedCategory("https://hookup-club.com"));
        assertEquals("Adult Content", WebBlockerEngine.getMatchedCategory("https://pornhub.com"));
        assertEquals("Adult Images / GIFs", WebBlockerEngine.getMatchedCategory("https://www.google.com/search?q=xxx+gif"));
    }
}

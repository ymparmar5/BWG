package com.example.focus;

import com.example.focus.engine.BlocklistUpdateEngine;

import org.junit.Assert;
import org.junit.Test;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

public class BlocklistUpdateEngineTest {

    @Test
    public void testSanitizeDomain() {
        Assert.assertEquals("bad-site.com", BlocklistUpdateEngine.sanitizeDomain("https://www.BAD-SITE.com/path?x=1"));
        Assert.assertEquals("sub.mirror.net", BlocklistUpdateEngine.sanitizeDomain("http://sub.mirror.net/watch"));
        Assert.assertNull(BlocklistUpdateEngine.sanitizeDomain("not a domain"));
        Assert.assertNull(BlocklistUpdateEngine.sanitizeDomain("localhost"));
        Assert.assertNull(BlocklistUpdateEngine.sanitizeDomain(""));
    }

    @Test
    public void testParseAndVerifyChecksumSuccessAndTamperFailure() throws Exception {
        Set<String> expected = new LinkedHashSet<>(Arrays.asList("alpha-adult.com", "beta-mirror.net"));
        String sha = BlocklistUpdateEngine.computeCanonicalSha256(expected);

        String validJson = "{"
                + "\"version\": 2,"
                + "\"updatedAt\": 1766640000000,"
                + "\"domains\": [\"https://www.beta-mirror.net/\", \"alpha-adult.com\", \"invalid host\"],"
                + "\"sha256\": \"" + sha + "\""
                + "}";

        BlocklistUpdateEngine.RulePack pack = BlocklistUpdateEngine.parseAndVerify(validJson, sha);
        Assert.assertEquals(2, pack.version);
        Assert.assertEquals(2, pack.domains.size());
        Assert.assertTrue(pack.domains.contains("alpha-adult.com"));
        Assert.assertTrue(pack.domains.contains("beta-mirror.net"));

        try {
            BlocklistUpdateEngine.parseAndVerify(validJson, "0000000000000000000000000000000000000000000000000000000000000000");
            Assert.fail("Expected SecurityException for mismatched SHA-256");
        } catch (SecurityException expectedEx) {
            Assert.assertTrue(expectedEx.getMessage().contains("SHA-256"));
        }
    }

    @Test
    public void testRejectsInvalidVersionOrEmptyDomains() {
        try {
            BlocklistUpdateEngine.parseAndVerify("{\"version\": 0, \"domains\": [\"a.com\"]}", "");
            Assert.fail("Should reject version 0");
        } catch (Exception ignored) {}

        try {
            BlocklistUpdateEngine.parseAndVerify("{\"version\": 1, \"domains\": []}", "");
            Assert.fail("Should reject empty domain list");
        } catch (Exception ignored) {}
    }
}

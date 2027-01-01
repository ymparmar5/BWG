package com.example.focus;

import com.example.focus.engine.ProfileDirectoryEngine;
import com.example.focus.model.CommunityProfile;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ProfileDirectoryEngineTest {

    @Test
    public void exactEmailLookupRespectsPrivacyAndNormalizesCase() {
        CommunityProfile alice = new CommunityProfile("@alice_1001", "Alice@Example.com", true, true, false, 300, 5, 3, "Focused");
        CommunityProfile bob = new CommunityProfile("@bob_2002", "bob@example.com", false, true, false, 500, 9, 4, "Disciplined");
        List<CommunityProfile> dir = Arrays.asList(alice, bob);

        assertTrue(ProfileDirectoryEngine.isValidEmail("alice@example.com"));
        assertFalse(ProfileDirectoryEngine.isValidEmail("not-an-email"));

        assertNotNull(ProfileDirectoryEngine.findByExactEmail(dir, "  ALICE@EXAMPLE.COM ", "viewer@example.com"));
        assertNull(ProfileDirectoryEngine.findByExactEmail(dir, "bob@example.com", "viewer@example.com"));
        assertNotNull(ProfileDirectoryEngine.findByExactEmail(dir, "bob@example.com", "bob@example.com"));
        assertNull(ProfileDirectoryEngine.findByExactEmail(dir, "alice@exam", "viewer@example.com"));
    }

    @Test
    public void ranksLeaderboardAndIdentifiesHighestScorer() {
        CommunityProfile a = new CommunityProfile("@a_1001", "a@ex.com", true, true, false, 200, 4, 2, "Builder");
        CommunityProfile b = new CommunityProfile("@b_2002", "b@ex.com", true, true, false, 750, 12, 4, "Disciplined");
        CommunityProfile hidden = new CommunityProfile("@h_3003", "h@ex.com", true, false, false, 9999, 50, 7, "Mastery");

        List<CommunityProfile> ranked = ProfileDirectoryEngine.rankLeaderboard(Arrays.asList(a, hidden, b));
        assertEquals(2, ranked.size());
        assertEquals("@b_2002", ranked.get(0).username);
        assertEquals(1, ranked.get(0).rank);
        assertEquals("@a_1001", ranked.get(1).username);
        assertEquals(2, ranked.get(1).rank);

        CommunityProfile top = ProfileDirectoryEngine.getHighestScorer(ranked);
        assertNotNull(top);
        assertEquals(750, top.points);
    }
}

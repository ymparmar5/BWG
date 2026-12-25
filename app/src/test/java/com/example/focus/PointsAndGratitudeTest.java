package com.example.focus;

import com.example.focus.engine.PointsEngine;
import com.example.focus.model.AchievementBadge;
import com.example.focus.model.GratitudeWinItem;

import org.json.JSONObject;
import org.junit.Assert;
import org.junit.Test;

import java.util.List;

public class PointsAndGratitudeTest {

    @Test
    public void testLevelProgression() {
        PointsEngine.LevelInfo l1 = PointsEngine.getLevelInfo(0);
        Assert.assertEquals(1, l1.level);
        Assert.assertEquals("Seed", l1.title);
        Assert.assertEquals(0f, l1.progressToNext, 0.001f);

        PointsEngine.LevelInfo l2 = PointsEngine.getLevelInfo(175);
        Assert.assertEquals(2, l2.level);
        Assert.assertEquals("Builder", l2.title);
        Assert.assertEquals(0.5f, l2.progressToNext, 0.001f);

        PointsEngine.LevelInfo l7 = PointsEngine.getLevelInfo(5000);
        Assert.assertEquals(7, l7.level);
        Assert.assertEquals("Mastery", l7.title);
        Assert.assertEquals(1f, l7.progressToNext, 0.001f);
    }

    @Test
    public void testBadgesUnlockProgress() {
        List<AchievementBadge> badges = PointsEngine.buildBadges(120, 10, 1, 2, 4, 7, 3);
        Assert.assertEquals(8, badges.size());

        // first_task (3/1 -> unlocked), urge_tamer (10/10 -> unlocked), first_journal (1/1 -> unlocked)
        Assert.assertTrue(badges.get(0).unlocked);
        Assert.assertTrue(badges.get(1).unlocked);
        Assert.assertTrue(badges.get(2).unlocked);
        // grateful_heart (2/3 -> locked)
        Assert.assertFalse(badges.get(3).unlocked);
        Assert.assertEquals(2, badges.get(3).current);
        // week_streak (7/7 -> unlocked), century (120/100 -> unlocked), thousand (120/1000 -> locked)
        Assert.assertTrue(badges.get(5).unlocked);
        Assert.assertTrue(badges.get(6).unlocked);
        Assert.assertFalse(badges.get(7).unlocked);
    }

    @Test
    public void testGratitudeWinJsonRoundTrip() throws Exception {
        GratitudeWinItem win = new GratitudeWinItem(
                "w-1", "I passed with 90%!", GratitudeWinItem.CAT_ACADEMIC, true, 12, 1766640000000L);
        JSONObject json = win.toJsonObject();
        GratitudeWinItem parsed = GratitudeWinItem.fromJsonObject(json);

        Assert.assertEquals("w-1", parsed.getId());
        Assert.assertEquals("I passed with 90%!", parsed.getMessage());
        Assert.assertEquals("ACADEMIC", parsed.getCategory());
        Assert.assertTrue(parsed.isPublic());
        Assert.assertEquals(12, parsed.getReactionsCount());
        Assert.assertEquals(1766640000000L, parsed.getCreatedAt());
    }
}

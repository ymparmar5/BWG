package com.example.focus;

import com.example.focus.engine.BrainRotModel;
import com.example.focus.engine.DailyReflectionEngine;

import org.junit.Assert;
import org.junit.Test;

public class DailyReflectionEngineTest {

    @Test
    public void testSummaryHeadlineAndDraftBody() {
        DailyReflectionEngine.ReflectionSummary s = new DailyReflectionEngine.ReflectionSummary(
                "2026-12-25", 3900L, 24, 15, 10, 7, 3, 5, 2, false
        );

        Assert.assertEquals(25, s.totalClipsWatched);
        Assert.assertEquals(BrainRotModel.STAGE_MILD_FATIGUE, s.brainState.stage);
        Assert.assertTrue(s.getHeadlineStats().contains("1h 5m"));
        Assert.assertTrue(s.getHeadlineStats().contains("25"));
        Assert.assertTrue(s.getHeadlineStats().contains("3/5"));

        String draft = s.buildJournalDraftBody();
        Assert.assertTrue(draft.contains("2026-12-25"));
        Assert.assertTrue(draft.contains("YT 15, IG 10"));
        Assert.assertTrue(draft.contains("Pomodoros: 2"));
        Assert.assertTrue(draft.contains("Tomorrow's #1 priority"));
    }
}

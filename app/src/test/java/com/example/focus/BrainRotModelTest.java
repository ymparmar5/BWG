package com.example.focus;

import com.example.focus.engine.BrainRotModel;

import org.junit.Assert;
import org.junit.Test;

public class BrainRotModelTest {

    @Test
    public void testStageProgressionAtResearchThresholds() {
        BrainRotModel.BrainRotState s0 = BrainRotModel.evaluate(0);
        Assert.assertEquals(BrainRotModel.STAGE_FRESH, s0.stage);
        Assert.assertEquals(0f, s0.rotProgress, 0.001f);
        Assert.assertEquals(20, s0.getClipsToNextStage());

        BrainRotModel.BrainRotState s20 = BrainRotModel.evaluate(20);
        Assert.assertEquals(BrainRotModel.STAGE_MILD_FATIGUE, s20.stage);
        Assert.assertEquals(10, s20.estimatedMinutes);

        BrainRotModel.BrainRotState s60 = BrainRotModel.evaluate(60);
        Assert.assertEquals(BrainRotModel.STAGE_STRAINED, s60.stage);
        Assert.assertEquals(30, s60.estimatedMinutes);

        BrainRotModel.BrainRotState s120 = BrainRotModel.evaluate(120);
        Assert.assertEquals(BrainRotModel.STAGE_DECAYING, s120.stage);
        Assert.assertEquals(60, s120.estimatedMinutes);

        BrainRotModel.BrainRotState s180 = BrainRotModel.evaluate(180);
        Assert.assertEquals(BrainRotModel.STAGE_ROTTEN, s180.stage);
        Assert.assertEquals(90, s180.estimatedMinutes);
        Assert.assertEquals(0, s180.getClipsToNextStage());

        BrainRotModel.BrainRotState s300 = BrainRotModel.evaluate(300);
        Assert.assertEquals(1f, s300.rotProgress, 0.001f);
        Assert.assertEquals(100, s300.decayPercent);
    }

    @Test
    public void testRotProgressIsStrictlyMonotonic() {
        float prev = -1f;
        for (int clips = 0; clips <= 260; clips++) {
            float cur = BrainRotModel.evaluate(clips).rotProgress;
            Assert.assertTrue("rotProgress must stay in [0,1]", cur >= 0f && cur <= 1f);
            Assert.assertTrue("rotProgress must never decrease as clips rise", cur >= prev);
            prev = cur;
        }
        Assert.assertTrue(BrainRotModel.RESEARCH_NOTE.contains("Psychological Bulletin"));
    }
}

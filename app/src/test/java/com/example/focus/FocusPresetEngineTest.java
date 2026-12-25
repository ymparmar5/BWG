package com.example.focus;

import com.example.focus.engine.FocusPresetEngine;

import org.junit.Assert;
import org.junit.Test;

public class FocusPresetEngineTest {

    @Test
    public void testPresetCycleAndNames() {
        Assert.assertEquals(FocusPresetEngine.PRESET_STUDY,
                FocusPresetEngine.getNextPreset(FocusPresetEngine.PRESET_NORMAL));
        Assert.assertEquals(FocusPresetEngine.PRESET_DEEP_WORK,
                FocusPresetEngine.getNextPreset(FocusPresetEngine.PRESET_STUDY));
        Assert.assertEquals(FocusPresetEngine.PRESET_SLEEP,
                FocusPresetEngine.getNextPreset(FocusPresetEngine.PRESET_DEEP_WORK));
        Assert.assertEquals(FocusPresetEngine.PRESET_NORMAL,
                FocusPresetEngine.getNextPreset(FocusPresetEngine.PRESET_SLEEP));

        Assert.assertEquals("Normal", FocusPresetEngine.getPresetName(FocusPresetEngine.PRESET_NORMAL));
        Assert.assertEquals("Study", FocusPresetEngine.getPresetName(FocusPresetEngine.PRESET_STUDY));
        Assert.assertEquals("Deep Work", FocusPresetEngine.getPresetName(FocusPresetEngine.PRESET_DEEP_WORK));
        Assert.assertEquals("Sleep", FocusPresetEngine.getPresetName(FocusPresetEngine.PRESET_SLEEP));
    }
}

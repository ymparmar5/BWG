package com.example.focus;

import com.example.focus.engine.BreathingEngine;
import com.example.focus.engine.BreathingEngine.PhaseState;
import com.example.focus.engine.FrequencyLibrary;
import com.example.focus.engine.MindMethodsLibrary;
import com.example.focus.model.BreathingProtocol;
import com.example.focus.model.FrequencyPreset;
import com.example.focus.model.MindMethodItem;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class MindAndBreathingTest {

    @Test
    public void breathingProtocolsFilterByGoalAndEvaluatePhysiologicalSigh() {
        List<BreathingProtocol> all = BreathingEngine.getAllProtocols();
        assertTrue(all.size() >= 8);

        List<BreathingProtocol> anxiety = BreathingEngine.filterByGoal(BreathingProtocol.GOAL_ANXIETY);
        assertFalse(anxiety.isEmpty());
        for (BreathingProtocol p : anxiety) {
            assertTrue(p.matchesGoal(BreathingProtocol.GOAL_ANXIETY));
        }

        BreathingProtocol sigh = BreathingEngine.findById(BreathingEngine.ID_PHYS_SIGH);
        assertEquals(9600L, sigh.cycleDurationMs);

        // First inhale rises smoothly
        PhaseState s1 = BreathingEngine.evaluate(sigh, 1200L);
        assertEquals(BreathingProtocol.PHASE_INHALE, s1.phase.type);
        assertTrue(s1.breathLevel > 0.2f && s1.breathLevel < 0.72f);

        // Second top-up sip reaches full lung peak
        PhaseState s2 = BreathingEngine.evaluate(sigh, 3100L);
        assertEquals(BreathingProtocol.PHASE_TOP_UP, s2.phase.type);
        assertTrue(s2.breathLevel >= 0.72f && s2.breathLevel <= 1.0f);

        // Exhale drops back toward 0
        PhaseState s3 = BreathingEngine.evaluate(sigh, 6600L);
        assertEquals(BreathingProtocol.PHASE_EXHALE, s3.phase.type);
        assertTrue(s3.breathLevel > 0.0f && s3.breathLevel < 0.9f);
    }

    @Test
    public void alternateNostrilAlternatesLeftAndRightCuesAcrossCycles() {
        BreathingProtocol alt = BreathingEngine.findById(BreathingEngine.ID_ALTERNATE_NOSTRIL);
        PhaseState cycle0In = BreathingEngine.evaluate(alt, 500L);
        assertEquals("Inhale Left", cycle0In.displayLabel);
        assertTrue(cycle0In.voiceCue.toLowerCase().contains("left"));

        PhaseState cycle0Out = BreathingEngine.evaluate(alt, 7000L);
        assertEquals("Exhale Right", cycle0Out.displayLabel);

        PhaseState cycle1In = BreathingEngine.evaluate(alt, alt.cycleDurationMs + 500L);
        assertEquals("Inhale Right", cycle1In.displayLabel);
        assertTrue(cycle1In.voiceCue.toLowerCase().contains("right"));
    }

    @Test
    public void meditationAndScienceLibrariesIncludeRequiredGuidesAndSafetyNotes() {
        List<MindMethodItem> meds = MindMethodsLibrary.getMeditationGuides();
        assertTrue(meds.size() >= 7);

        MindMethodItem trataka = MindMethodsLibrary.findById("med_trataka");
        assertNotNull(trataka);
        assertEquals(MindMethodItem.SESSION_TRATAKA_DOT, trataka.sessionMode);
        assertTrue(trataka.safetyNote.toLowerCase().contains("epilepsy"));
        assertFalse(trataka.steps.isEmpty());

        MindMethodItem kundalini = MindMethodsLibrary.findById("med_kundalini");
        assertNotNull(kundalini);
        assertFalse(kundalini.safetyNote.isEmpty());
        assertFalse(kundalini.steps.isEmpty());

        List<MindMethodItem> science = MindMethodsLibrary.getScientificMethods();
        assertTrue(science.size() >= 10);
        for (MindMethodItem m : science) {
            assertFalse(m.actionTarget.isEmpty());
            assertFalse(m.scienceSummary.isEmpty());
        }
    }

    @Test
    public void frequencyLibraryProvidesPureBinauralAndGoalFilters() {
        List<FrequencyPreset> all = FrequencyLibrary.getAllPresets();
        assertTrue(all.size() >= 10);

        FrequencyPreset gamma = FrequencyLibrary.findById(FrequencyLibrary.ID_GAMMA_40);
        assertEquals(40.0, gamma.getBeatFrequencyHz(), 0.001);
        assertTrue(gamma.requiresHeadphones);

        FrequencyPreset mindBlank = FrequencyLibrary.findById(FrequencyLibrary.ID_MIND_BLANK_45);
        assertEquals(4.5, mindBlank.getBeatFrequencyHz(), 0.001);
        assertTrue(mindBlank.matchesGoal(FrequencyPreset.GOAL_MIND_BLANK));
        assertTrue(mindBlank.matchesGoal(FrequencyPreset.GOAL_ANXIETY));

        List<FrequencyPreset> anxiety = FrequencyLibrary.filterByGoal(FrequencyPreset.GOAL_ANXIETY);
        assertFalse(anxiety.isEmpty());
        for (FrequencyPreset p : anxiety) {
            assertTrue(p.matchesGoal(FrequencyPreset.GOAL_ANXIETY));
        }

        FrequencyPreset tone432 = FrequencyLibrary.findById(FrequencyLibrary.ID_TONE_432);
        assertEquals(0.0, tone432.getBeatFrequencyHz(), 0.001);
        assertFalse(tone432.requiresHeadphones);
    }
}

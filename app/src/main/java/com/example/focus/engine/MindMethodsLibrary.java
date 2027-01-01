package com.example.focus.engine;

import com.example.focus.model.BreathingProtocol;
import com.example.focus.model.MindMethodItem;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Curated offline library of authentic meditation practices (Trataka, Kundalini, Vipassana,
 * Yoga Nidra/NSDR, Body Scan, Metta, Mantra) and scientific focus/habit methods.
 */
public final class MindMethodsLibrary {

    private MindMethodsLibrary() {}

    public static List<MindMethodItem> getMeditationGuides() {
        List<MindMethodItem> list = new ArrayList<>();

        list.add(new MindMethodItem(
                "med_trataka",
                MindMethodItem.CATEGORY_MEDITATION,
                "Trataka",
                "Steady single-point gazing",
                "med_trataka",
                Arrays.asList(BreathingProtocol.GOAL_FOCUS, BreathingProtocol.GOAL_STRESS),
                "Deep focus, mental stillness, and reducing scattered attention",
                "Classical Hatha Yoga dharana (concentration) practice. Anchoring visual attention on one still point quiets external sensory input and trains sustained focus.",
                "Sit upright in a dimly lit room. Remove glasses or contacts if comfortable. Place a candle flame (or use the on-screen dot) at eye level, roughly arm's length away.",
                5,
                Arrays.asList(
                        "Take three slow breaths and relax your jaw and shoulders.",
                        "Fix a steady, soft gaze on the tip of the wick or the center dot on screen. Let thoughts pass without following them.",
                        "Do not force past sharp pain — if eyes sting or tear naturally, blink softly and close them.",
                        "Internal gazing (Antaranga): with eyes closed, gently notice the lingering afterimage between the eyebrows until it fades.",
                        "Finish with palming: rub palms together until warm and cup them gently over closed eyes without pressure."
                ),
                "Avoid flickering candle Trataka if you have epilepsy or seizure history. Consult an eye doctor before practicing if you have glaucoma, cataracts, severe dry eyes, retinal detachment, or eye surgery within 3 months. Start with 2–3 minutes.",
                MindMethodItem.SESSION_TRATAKA_DOT,
                "Sit upright and soften your shoulders. Rest your gaze gently on the center dot.",
                "If your eyes water or feel tired, close them softly and watch the quiet afterimage.",
                "Slowly close your eyes, warm your palms together, and rest them gently over your eyelids.",
                MindMethodItem.TARGET_NONE,
                "Start Gazing Session"
        ));

        list.add(new MindMethodItem(
                "med_kundalini",
                MindMethodItem.CATEGORY_MEDITATION,
                "Kundalini Grounding",
                "Breath, spine & mantra stillness",
                "med_kundalini",
                Arrays.asList(BreathingProtocol.GOAL_STRESS, BreathingProtocol.GOAL_ANXIETY, BreathingProtocol.GOAL_ENERGY),
                "Nervous system grounding, emotional release, and steady alertness",
                "Combines steady pranayama, vocal mantra vibration (e.g., Sat Nam), and upright posture. Humming and lengthened exhales stimulate the vagus nerve and shift toward parasympathetic calm.",
                "Sit cross-legged or upright in a firm chair with both feet flat on the floor for grounding. Lengthen your spine and tuck the chin slightly.",
                5,
                Arrays.asList(
                        "Rest hands on your knees or palms pressed lightly at the center of your chest. Close your eyes and focus gently between the eyebrows.",
                        "Breathe slowly and deeply through the nose. Let the exhale last slightly longer than the inhale (never force rapid breathwork as a beginner).",
                        "Optional mantra: silently think 'Sat' on the inhale and 'Nam' on the exhale to give a racing mind a steady anchor.",
                        "Start short: 3 to 11 minutes max while building consistency.",
                        "Close by taking one full inhale, relaxing gently, and grounding — drink water, stretch your legs, and stand up slowly."
                ),
                "Avoid intense or rapid Kundalini kriyas (like forceful Breath of Fire) if pregnant, managing heart/blood-pressure issues, epilepsy, bipolar mania, psychosis, or severe panic/trauma without a trauma-informed teacher. Stop immediately if dizzy.",
                MindMethodItem.SESSION_STANDARD,
                "Sit tall with both feet grounded. Close your eyes and notice your natural breath.",
                "Silently repeat Sat on the inhale and Nam on the exhale, keeping your jaw relaxed.",
                "Let the breath return to normal. Sit quietly for a moment, then drink water and stretch gently.",
                MindMethodItem.TARGET_NONE,
                "Start Grounding Session"
        ));

        list.add(new MindMethodItem(
                "med_vipassana",
                MindMethodItem.CATEGORY_MEDITATION,
                "Vipassana (Insight)",
                "Non-reactive breath observation",
                "med_vipassana",
                Arrays.asList(BreathingProtocol.GOAL_ANXIETY, BreathingProtocol.GOAL_FOCUS, BreathingProtocol.GOAL_STRESS),
                "Calming rumination, building equanimity, and spotting urges early",
                "Neuroimaging studies link sustained mindfulness/insight practice with lower amygdala reactivity and improved attention regulation and emotional awareness.",
                "Sit upright and alert on a cushion or chair, spine balanced without stiffness, eyes closed.",
                10,
                Arrays.asList(
                        "Anchor your awareness on natural breath sensations at the nostrils or the rising and falling of the belly. Do not control the breath.",
                        "When thoughts, plans, or worries pull you away, mentally note 'thinking' or 'planning' neutrally and return to the breath.",
                        "Notice bodily sensations (warmth, tingling, tightness) as changing events that arise and pass away.",
                        "Practice equanimity: neither chase pleasant thoughts nor fight uncomfortable ones."
                ),
                "If intense emotions or distress arise, open your eyes, feel your feet against the floor, and switch to slow extended-exhale breathing.",
                MindMethodItem.SESSION_STANDARD,
                "Notice the natural breath at your nostrils or belly. There is nothing to fix or control.",
                "When the mind drifts, gently note thinking and return to the next breath.",
                "Take one relaxed breath and notice the stillness around you before opening your eyes.",
                MindMethodItem.TARGET_NONE,
                "Start Insight Session"
        ));

        list.add(new MindMethodItem(
                "med_yoga_nidra",
                MindMethodItem.CATEGORY_MEDITATION,
                "Yoga Nidra (NSDR)",
                "Non-Sleep Deep Rest recovery",
                "med_yoga_nidra",
                Arrays.asList(BreathingProtocol.GOAL_SLEEP, BreathingProtocol.GOAL_STRESS, BreathingProtocol.GOAL_ANXIETY),
                "Recovering from mental fatigue, sleep debt, and afternoon burnout",
                "Systematic body rotation and conscious relaxation shift brainwaves toward alpha/theta states. PET research indicates Yoga Nidra can elevate dopamine tone while lowering cortisol and sympathetic arousal.",
                "Lie flat on your back (Savasana) with a thin pillow under your head or knees. Keep warm with a light blanket.",
                15,
                Arrays.asList(
                        "Set a brief positive intention (Sankalpa) silently three times, e.g., 'I am calm and rested.'",
                        "Rotate awareness smoothly without moving: right hand, right arm, right side, left hand, left arm, left side, face, chest, legs.",
                        "Watch the natural rise and fall of the breath at the belly for several quiet cycles.",
                        "Sense opposites: imagine heaviness sinking into the floor, then lightness drifting upward.",
                        "Rest in quiet awareness, repeat your intention, wiggle fingers and toes, and roll slowly to your side before rising."
                ),
                "Safe for most people; if lying flat feels uncomfortable, practice reclined on a supportive chair or sofa.",
                MindMethodItem.SESSION_STANDARD,
                "Lie comfortably and state a short calm intention silently three times.",
                "Move your awareness slowly through hands, arms, shoulders, face, chest, and legs without moving.",
                "Return to your breath, gently wiggle your fingers and toes, and sit up slowly.",
                MindMethodItem.TARGET_NONE,
                "Start NSDR Session"
        ));

        list.add(new MindMethodItem(
                "med_body_scan",
                MindMethodItem.CATEGORY_MEDITATION,
                "Body Scan (MBSR)",
                "Release hidden physical tension",
                "med_metta",
                Arrays.asList(BreathingProtocol.GOAL_ANXIETY, BreathingProtocol.GOAL_STRESS, BreathingProtocol.GOAL_SLEEP),
                "Easing physical stress, jaw/shoulder tension, and bedtime restlessness",
                "Core technique of Mindfulness-Based Stress Reduction (MBSR). Systematically scanning bodily sensations reduces default-mode rumination and improves pain and stress regulation.",
                "Sit comfortably or lie down with hands resting loosely open.",
                10,
                Arrays.asList(
                        "Begin by noticing where your body meets the chair, bed, or floor.",
                        "Sweep attention slowly from your toes upward through calves, knees, thighs, hips, belly, chest, shoulders, jaw, and eyes.",
                        "Label sensations neutrally — warm, tight, pulsing, heavy, or blank.",
                        "Whenever you notice tightness, exhale slowly and soften around that muscle group."
                ),
                "No need to force relaxation — simply observing tension without fighting it often lets it drop on its own.",
                MindMethodItem.SESSION_STANDARD,
                "Bring awareness to the points where your body touches the surface beneath you.",
                "Continue sweeping gently upward, softening the jaw, neck, and shoulders on each exhale.",
                "Take a full breath into the whole body and gently return to the room.",
                MindMethodItem.TARGET_NONE,
                "Start Body Scan"
        ));

        list.add(new MindMethodItem(
                "med_metta",
                MindMethodItem.CATEGORY_MEDITATION,
                "Loving-Kindness (Metta)",
                "Calm social stress & self-criticism",
                "med_metta",
                Arrays.asList(BreathingProtocol.GOAL_STRESS, BreathingProtocol.GOAL_ANXIETY),
                "Softening harsh self-talk, irritability, and interpersonal tension",
                "Compassion-based meditation research shows reductions in self-criticism, social stress reactivity, and negative affect alongside stronger positive emotional tone.",
                "Sit comfortably with hands resting over your lap or chest. Eyes gently closed.",
                10,
                Arrays.asList(
                        "Start with yourself, silently repeating: 'May I be safe. May I be healthy. May I live with ease.'",
                        "Bring to mind someone you appreciate and silently offer the same wishes to them.",
                        "Extend those wishes to a neutral acquaintance (someone you pass daily).",
                        "If comfortable, include someone mildly difficult, keeping your own boundaries clear.",
                        "Rest briefly extending calm goodwill outward to everyone around you."
                ),
                "If repeating phrases toward yourself feels forced at first, begin with someone easy to appreciate and come back to yourself later.",
                MindMethodItem.SESSION_STANDARD,
                "Rest attention around your chest. Silently wish: may I be safe, healthy, and at ease.",
                "Expand those quiet wishes outward to a loved one, then a neutral person.",
                "Pause in quiet gratitude for a moment before opening your eyes.",
                MindMethodItem.TARGET_NONE,
                "Start Metta Session"
        ));

        list.add(new MindMethodItem(
                "med_so_ham",
                MindMethodItem.CATEGORY_MEDITATION,
                "So-Ham Mantra Focus",
                "Gentle inner sound anchor",
                "med_focus_breath",
                Arrays.asList(BreathingProtocol.GOAL_FOCUS, BreathingProtocol.GOAL_ANXIETY),
                "Breaking repetitive overthinking loops and easing into deep study",
                "Focused-attention mantra practice uses a rhythmic silent syllable paired with breathing to interrupt verbal rumination in the brain's language loop.",
                "Sit upright with relaxed eyelids and natural nose breathing.",
                5,
                Arrays.asList(
                        "Breathe quietly through your nose without forcing the depth.",
                        "On each natural inhale, hear the silent sound 'So'.",
                        "On each natural exhale, hear the silent sound 'Ham'.",
                        "Whenever your attention jumps to a thought or notification, gently resume on the next breath."
                ),
                "Effortless rhythm beats strict counting — if the mantra speeds up, just pause and let one quiet breath happen naturally.",
                MindMethodItem.SESSION_STANDARD,
                "Pair each natural inhale with the silent sound So, and each exhale with Ham.",
                "Keep the repetition soft and unhurried, letting thoughts drift past.",
                "Release the mantra and sit in quiet awareness for a few breaths.",
                MindMethodItem.TARGET_NONE,
                "Start Mantra Session"
        ));

        return Collections.unmodifiableList(list);
    }

    public static List<MindMethodItem> getScientificMethods() {
        List<MindMethodItem> list = new ArrayList<>();

        list.add(new MindMethodItem(
                "sci_cyclic_sigh",
                MindMethodItem.CATEGORY_SCIENCE,
                "Cyclic Sighing (Balban 2023)",
                "Fastest nervous-system downshift",
                "med_focus_breath",
                Arrays.asList(BreathingProtocol.GOAL_ANXIETY, BreathingProtocol.GOAL_STRESS),
                "Resetting acute stress or anxiety in 1–5 minutes",
                "Stanford RCT (Cell Reports Medicine, 2023) showed 5 min/day of double-inhale + long exhale outperformed mindfulness alone on daily mood and lowered resting respiration rate.",
                "Seated or standing, relax your shoulders.",
                3,
                Arrays.asList(
                        "Inhale through the nose until ~70% full.",
                        "Take one short second sip of air to fully expand the lungs.",
                        "Exhale slowly and completely through the mouth or nose."
                ),
                "Keep the top-up sip gentle to avoid lightheadedness.",
                MindMethodItem.SESSION_BREATHING,
                "", "", "",
                MindMethodItem.TARGET_BREATHING,
                "Open Breathing Guide"
        ));

        list.add(new MindMethodItem(
                "sci_pomodoro_ultradian",
                MindMethodItem.CATEGORY_SCIENCE,
                "Pomodoro & Ultradian Blocks",
                "25/5 · 50/10 · 90/20 rhythm",
                "med_trataka",
                Arrays.asList(BreathingProtocol.GOAL_FOCUS, BreathingProtocol.GOAL_ENERGY),
                "Deep study/coding without mental burnout",
                "Human alertness peaks in ~90-minute Basic Rest-Activity Cycles (Kleitman). Pairing bounded focus sprints with offline breaks prevents attention decay.",
                "Pick one task, silence distractions, and start a timer.",
                25,
                Arrays.asList(
                        "Choose 25/5 for starting momentum, 50/10 for flow, or 90/20 for deep blocks.",
                        "Work strictly on one single task until the timer finishes.",
                        "Take the break away from screens — hydrate, stretch, or look 20ft away."
                ),
                "Skip back-to-back 90-minute sprints without recovery.",
                MindMethodItem.SESSION_STANDARD,
                "", "", "",
                MindMethodItem.TARGET_POMODORO,
                "Open Focus Timer"
        ));

        list.add(new MindMethodItem(
                "sci_woop_if_then",
                MindMethodItem.CATEGORY_SCIENCE,
                "WOOP & If-Then Plans",
                "Implementation intentions",
                "med_vipassana",
                Arrays.asList(BreathingProtocol.GOAL_FOCUS, BreathingProtocol.GOAL_STRESS),
                "Following through even when tired or distracted",
                "Peter Gollwitzer's & Gabriele Oettingen's meta-analyses show specifying 'If X obstacle happens, then I will do Y' markedly boosts goal completion.",
                "Write one concrete obstacle before starting important work.",
                2,
                Arrays.asList(
                        "Wish: pick the meaningful task.",
                        "Outcome: picture finishing it calmly.",
                        "Obstacle: name your real trigger (boredom, phone, fatigue).",
                        "Plan: write 'If [obstacle], then I will [tiny action].'"
                ),
                "",
                MindMethodItem.SESSION_STANDARD,
                "", "", "",
                MindMethodItem.TARGET_POMODORO,
                "Open Tasks & WOOP"
        ));

        list.add(new MindMethodItem(
                "sci_habit_never_miss_twice",
                MindMethodItem.CATEGORY_SCIENCE,
                "Habit Stacking & Never Miss Twice",
                "Consistent low-friction routines",
                "med_kundalini",
                Arrays.asList(BreathingProtocol.GOAL_FOCUS, BreathingProtocol.GOAL_ENERGY),
                "Building long-term habits & recurring goals without guilt",
                "Habit automaticity grows over ~66 days on average (Lally et al., 2010). A single missed day has minimal impact if you resume the next scheduled day.",
                "Anchor each new habit right after an existing daily cue.",
                5,
                Arrays.asList(
                        "Define a tiny repeatable trigger and repeat schedule.",
                        "Log a quick note on what helped or blocked you.",
                        "Never skip two scheduled days in a row."
                ),
                "",
                MindMethodItem.SESSION_STANDARD,
                "", "", "",
                MindMethodItem.TARGET_HABITS,
                "Open Habits & Goals"
        ));

        list.add(new MindMethodItem(
                "sci_eisenhower",
                MindMethodItem.CATEGORY_SCIENCE,
                "Eisenhower Matrix (Q1–Q4)",
                "Urgent vs. Important triage",
                "med_trataka",
                Arrays.asList(BreathingProtocol.GOAL_FOCUS, BreathingProtocol.GOAL_STRESS),
                "Clearing overwhelm by cutting low-value busywork",
                "Separating urgency from importance prevents reactive stress and protects Q2 deep work (learning, health, long-term goals).",
                "Sort tasks into Do, Schedule, Quick, or Drop.",
                5,
                Arrays.asList(
                        "Q1 (Do First): urgent and important deadlines.",
                        "Q2 (Deep Focus): important but not urgent — protect this time.",
                        "Q3 (Quick): urgent but minor — batch them.",
                        "Q4 (Drop): neither — remove to reduce cognitive load."
                ),
                "",
                MindMethodItem.SESSION_STANDARD,
                "", "", "",
                MindMethodItem.TARGET_MATRIX,
                "Open Priority Matrix"
        ));

        list.add(new MindMethodItem(
                "sci_timeboxing",
                MindMethodItem.CATEGORY_SCIENCE,
                "Time-Boxing (Parkinson's Law)",
                "Assign explicit start & end slots",
                "med_focus_breath",
                Arrays.asList(BreathingProtocol.GOAL_FOCUS),
                "Ending procrastination on open-ended tasks",
                "Tasks expand to fill whatever unallocated time exists. Assigning a specific time block reduces decision fatigue and starts action faster.",
                "Give your top 2–3 tasks a concrete daily window.",
                5,
                Arrays.asList(
                        "Estimate realistic minutes (add a small buffer).",
                        "Place the hardest task during your sharpest energy hours.",
                        "Stop when the box ends and review progress."
                ),
                "",
                MindMethodItem.SESSION_STANDARD,
                "", "", "",
                MindMethodItem.TARGET_TIMETABLE,
                "Open Daily Schedule"
        ));

        list.add(new MindMethodItem(
                "sci_notif_batching",
                MindMethodItem.CATEGORY_SCIENCE,
                "Notification Batching (3×/day)",
                "Eliminate context-switching residue",
                "med_yoga_nidra",
                Arrays.asList(BreathingProtocol.GOAL_FOCUS, BreathingProtocol.GOAL_ANXIETY, BreathingProtocol.GOAL_STRESS),
                "Lowering anxiety and regaining deep focus blocks",
                "Gloria Mark's interruption studies and Kushlev & Dunn (2015) found checking messages in 3 scheduled batches cuts daily stress and preserves attention.",
                "Hold non-urgent alerts quietly for morning, afternoon, and evening digests.",
                2,
                Arrays.asList(
                        "Turn on Notification Filter for distracting apps.",
                        "Keep calls/urgent apps allowed.",
                        "Review batched alerts intentionally 3 times daily."
                ),
                "",
                MindMethodItem.SESSION_STANDARD,
                "", "", "",
                MindMethodItem.TARGET_NOTIF_BATCH,
                "Open Notification Filter"
        ));

        list.add(new MindMethodItem(
                "sci_urge_surfing",
                MindMethodItem.CATEGORY_SCIENCE,
                "Urge Surfing (5s Mindful Delay)",
                "Pause between impulse and click",
                "med_metta",
                Arrays.asList(BreathingProtocol.GOAL_ANXIETY, BreathingProtocol.GOAL_FOCUS),
                "Breaking automatic app-opening habits without strict bans",
                "Adding a short friction delay interrupts automatic habit loops and engages prefrontal reflection so urges peak and pass on their own.",
                "Select only your top distracting apps for a 5-second pause.",
                1,
                Arrays.asList(
                        "Pick the apps you open on autopilot.",
                        "When the pause screen appears, take one slow exhale.",
                        "Decide consciously: continue briefly or close."
                ),
                "",
                MindMethodItem.SESSION_STANDARD,
                "", "", "",
                MindMethodItem.TARGET_APP_CONTROLS,
                "Manage App Pauses"
        ));

        list.add(new MindMethodItem(
                "sci_n_of_1",
                MindMethodItem.CATEGORY_SCIENCE,
                "7-Day Self-Experiments",
                "Measure what actually helps you",
                "med_vipassana",
                Arrays.asList(BreathingProtocol.GOAL_FOCUS, BreathingProtocol.GOAL_STRESS),
                "Testing one change against your real screen-time baseline",
                "N-of-1 behavioral trials replace guesswork with personal data: compare 7 days before vs. 7 days during one single rule change.",
                "Pick one experiment and leave everything else constant.",
                7,
                Arrays.asList(
                        "Capture your 7-day baseline automatically.",
                        "Run one rule (e.g., Morning Calm or Batch Notifications) for 7 days.",
                        "Keep it only if your own numbers improve."
                ),
                "",
                MindMethodItem.SESSION_STANDARD,
                "", "", "",
                MindMethodItem.TARGET_EXPERIMENTS,
                "Open Self-Experiments"
        ));

        list.add(new MindMethodItem(
                "sci_open_loop",
                MindMethodItem.CATEGORY_SCIENCE,
                "Open-Loop Parking & Reflection",
                "Offload unfinished worries onto paper",
                "med_yoga_nidra",
                Arrays.asList(BreathingProtocol.GOAL_SLEEP, BreathingProtocol.GOAL_STRESS, BreathingProtocol.GOAL_ANXIETY),
                "Quieting racing thoughts before sleep and after work",
                "Masicampo & Baumeister (2011) showed writing down a concrete next step closes the Zeigarnik loop, freeing working memory and improving sleep onset.",
                "Write down unfinished mental tabs in 2 minutes.",
                3,
                Arrays.asList(
                        "List the 1–3 unfinished tasks still looping in your head.",
                        "Write the very next tiny step for each.",
                        "Close with one honest win from today."
                ),
                "",
                MindMethodItem.SESSION_STANDARD,
                "", "", "",
                MindMethodItem.TARGET_JOURNAL,
                "Open Journal & Notes"
        ));

        return Collections.unmodifiableList(list);
    }

    public static MindMethodItem findById(String id) {
        if (id != null) {
            for (MindMethodItem m : getMeditationGuides()) {
                if (id.equals(m.id)) return m;
            }
            for (MindMethodItem m : getScientificMethods()) {
                if (id.equals(m.id)) return m;
            }
        }
        return getMeditationGuides().get(0);
    }
}

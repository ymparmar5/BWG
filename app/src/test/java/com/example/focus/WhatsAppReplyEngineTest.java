package com.example.focus;

import com.example.focus.engine.WhatsAppReplyEngine;
import com.example.focus.model.WhatsAppReplyConfig;
import com.example.focus.model.WhatsAppReplyOption;

import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class WhatsAppReplyEngineTest {

    @Before
    public void setUp() {
        WhatsAppReplyEngine.clearRuntimeState();
    }

    @Test
    public void testPackageDetection() {
        assertTrue(WhatsAppReplyEngine.isWhatsAppPackage("com.whatsapp", false));
        assertFalse(WhatsAppReplyEngine.isWhatsAppPackage("com.whatsapp.w4b", false));
        assertTrue(WhatsAppReplyEngine.isWhatsAppPackage("com.whatsapp.w4b", true));
        assertFalse(WhatsAppReplyEngine.isWhatsAppPackage("com.instagram.android", true));
    }

    @Test
    public void testPhoneAndNameMatching() {
        assertTrue(WhatsAppReplyEngine.matchesContact("+91 98765 43210", "9876543210"));
        assertTrue(WhatsAppReplyEngine.matchesContact("098765-43210", "+919876543210"));
        assertTrue(WhatsAppReplyEngine.matchesContact("Rahul Office", "rahul"));
        assertFalse(WhatsAppReplyEngine.matchesContact("+91 99999 88888", "9876543210"));
    }

    @Test
    public void testTargetModes() {
        WhatsAppReplyConfig cfg = new WhatsAppReplyConfig();
        cfg.addSelectedContact("+91 98765 43210");
        cfg.addSelectedContact("Client A");

        cfg.setTargetMode(WhatsAppReplyConfig.TARGET_ALL);
        assertTrue(WhatsAppReplyEngine.shouldReplyToSender("Anyone", cfg));

        cfg.setTargetMode(WhatsAppReplyConfig.TARGET_SELECTED_ONLY);
        assertTrue(WhatsAppReplyEngine.shouldReplyToSender("9876543210", cfg));
        assertTrue(WhatsAppReplyEngine.shouldReplyToSender("Client A (Work)", cfg));
        assertFalse(WhatsAppReplyEngine.shouldReplyToSender("Random Friend", cfg));

        cfg.setTargetMode(WhatsAppReplyConfig.TARGET_EXCLUDE_SELECTED);
        assertFalse(WhatsAppReplyEngine.shouldReplyToSender("9876543210", cfg));
        assertTrue(WhatsAppReplyEngine.shouldReplyToSender("Random Friend", cfg));

        cfg.setTargetMode(WhatsAppReplyConfig.TARGET_UNKNOWN_ONLY);
        assertTrue(WhatsAppReplyEngine.shouldReplyToSender("+91 98765 43210", cfg));
        assertTrue(WhatsAppReplyEngine.shouldReplyToSender("~Alex", cfg));
        assertFalse(WhatsAppReplyEngine.shouldReplyToSender("Mom", cfg));
        assertTrue(WhatsAppReplyEngine.shouldReplyToSender("Client A", cfg, false));
        assertFalse(WhatsAppReplyEngine.shouldReplyToSender("+91 98765 43210", cfg, true));
    }

    @Test
    public void testUnknownNumberHeuristic() {
        assertTrue(WhatsAppReplyEngine.looksLikeUnsavedNumber("+91 98765 43210"));
        assertTrue(WhatsAppReplyEngine.looksLikeUnsavedNumber("(555) 123-4567"));
        assertTrue(WhatsAppReplyEngine.looksLikeUnsavedNumber("~Unknown Shop"));
        assertFalse(WhatsAppReplyEngine.looksLikeUnsavedNumber("Rahul Office"));
        assertFalse(WhatsAppReplyEngine.looksLikeUnsavedNumber("12345"));
    }

    @Test
    public void testParseMcqChoiceIndex() {
        assertEquals(0, WhatsAppReplyEngine.parseMcqChoiceIndex("1", 5));
        assertEquals(1, WhatsAppReplyEngine.parseMcqChoiceIndex(" 2. ", 5));
        assertEquals(2, WhatsAppReplyEngine.parseMcqChoiceIndex("#3", 5));
        assertEquals(3, WhatsAppReplyEngine.parseMcqChoiceIndex("Option 4)", 5));
        assertEquals(-1, WhatsAppReplyEngine.parseMcqChoiceIndex("6", 5));
        assertEquals(-1, WhatsAppReplyEngine.parseMcqChoiceIndex("0", 5));
        assertEquals(-1, WhatsAppReplyEngine.parseMcqChoiceIndex("hello", 5));
    }

    @Test
    public void testMcqMenuAndFollowUpReplyFlow() {
        WhatsAppReplyConfig cfg = new WhatsAppReplyConfig();
        cfg.setEnabled(true);
        cfg.setReplyMode(WhatsAppReplyConfig.REPLY_MODE_MCQ_MENU);
        cfg.setCooldownMinutes(5);

        long t0 = 1_000_000L;
        String firstReply = WhatsAppReplyEngine.computeReplyMessage("Rahul", "Hey", cfg, t0);
        assertNotNull(firstReply);
        assertTrue(firstReply.contains("1. Ask for Appointment"));
        assertTrue(firstReply.contains("2. Is This Work Important?"));
        assertTrue(firstReply.contains("3. Will Call Later"));

        // Non-numeric follow-up inside cooldown should be ignored
        assertNull(WhatsAppReplyEngine.computeReplyMessage("Rahul", "Are you there?", cfg, t0 + 10_000L));

        // Valid MCQ selection inside cooldown MUST send the matching predefined message immediately
        String chosenReply = WhatsAppReplyEngine.computeReplyMessage("Rahul", "2", cfg, t0 + 20_000L);
        assertNotNull(chosenReply);
        assertEquals(cfg.getEnabledOptions().get(1).getReplyText(), chosenReply);

        // Immediately after MCQ answer, another message is throttled by cooldown
        assertNull(WhatsAppReplyEngine.computeReplyMessage("Rahul", "Thanks", cfg, t0 + 30_000L));

        // After cooldown expires, a fresh MCQ menu is sent
        String afterCooldown = WhatsAppReplyEngine.computeReplyMessage("Rahul", "Hi again", cfg, t0 + 6 * 60_000L);
        assertNotNull(afterCooldown);
        assertTrue(afterCooldown.contains("1. Ask for Appointment"));
    }

    @Test
    public void testDirectSingleReplyAndDisabledOptions() {
        WhatsAppReplyConfig cfg = new WhatsAppReplyConfig();
        cfg.setEnabled(true);
        cfg.setReplyMode(WhatsAppReplyConfig.REPLY_MODE_DIRECT);
        cfg.setCooldownMinutes(5);
        cfg.getOptions().get(0).setEnabled(false); // Disabled from MCQ menu
        cfg.setDirectOptionId(cfg.getOptions().get(2).getId()); // "Will Call Later"

        String menu = cfg.buildMcqMenuMessage();
        assertFalse(menu.contains("Ask for Appointment"));
        assertTrue(menu.startsWith(cfg.getMenuIntro() + "\n1. Is This Work Important?"));

        long t0 = 500_000L;
        String direct = WhatsAppReplyEngine.computeReplyMessage("Boss", "Call?", cfg, t0);
        assertEquals(cfg.getOptions().get(2).getReplyText(), direct);
        assertNull(WhatsAppReplyEngine.computeReplyMessage("Boss", "Hello?", cfg, t0 + 60_000L));
    }

    @Test
    public void testJsonSerializationRoundTrip() throws Exception {
        WhatsAppReplyConfig original = new WhatsAppReplyConfig();
        original.setEnabled(true);
        original.setTargetMode(WhatsAppReplyConfig.TARGET_SELECTED_ONLY);
        original.setReplyMode(WhatsAppReplyConfig.REPLY_MODE_MCQ_MENU);
        original.setIncludeWhatsAppBusiness(false);
        original.setReplyToGroups(true);
        original.setOnlyDuringFocusOrBedtime(true);
        original.setCooldownMinutes(15);
        original.setMenuIntro("Custom Intro:");
        original.addSelectedContact("+91 9876543210");
        original.getOptions().add(new WhatsAppReplyOption("Price Quote", "Please share requirements for a quote.", true));
        original.setDirectOptionId(original.getOptions().get(1).getId());

        JSONObject json = original.toJsonObject();
        WhatsAppReplyConfig restored = WhatsAppReplyConfig.fromJsonObject(json);

        assertTrue(restored.isEnabled());
        assertEquals(WhatsAppReplyConfig.TARGET_SELECTED_ONLY, restored.getTargetMode());
        assertEquals(WhatsAppReplyConfig.REPLY_MODE_MCQ_MENU, restored.getReplyMode());
        assertFalse(restored.isIncludeWhatsAppBusiness());
        assertTrue(restored.isReplyToGroups());
        assertTrue(restored.isOnlyDuringFocusOrBedtime());
        assertEquals(15, restored.getCooldownMinutes());
        assertEquals("Custom Intro:", restored.getMenuIntro());
        assertEquals(1, restored.getSelectedContacts().size());
        assertEquals("+91 9876543210", restored.getSelectedContacts().get(0));
        assertEquals(original.getOptions().size(), restored.getOptions().size());
        assertEquals("Price Quote", restored.getOptions().get(restored.getOptions().size() - 1).getLabel());
        assertEquals(original.getDirectOptionId(), restored.getDirectOptionId());
    }
}

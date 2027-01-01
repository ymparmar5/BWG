package com.example.focus;

import com.example.focus.engine.ChatPermissionEngine;
import com.example.focus.model.ChatConversation;

import org.junit.Test;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ChatPermissionEngineTest {

    @Test
    public void blocksMessagesUntilAcceptedAndRespectsBlockList() {
        ChatConversation pending = new ChatConversation(
                "c1", "@calm_falcon_4821", ChatConversation.STATUS_PENDING, false, "Hey!", 1000L);
        assertTrue(ChatPermissionEngine.canAcceptOrDecline(pending));
        assertFalse(ChatPermissionEngine.canSendMessage(pending, false, "Hello there"));

        ChatConversation outgoing = new ChatConversation(
                "c2", "@wise_owl_1234", ChatConversation.STATUS_PENDING, true, "Hi!", 1000L);
        assertFalse(ChatPermissionEngine.canAcceptOrDecline(outgoing));
        assertFalse(ChatPermissionEngine.canSendMessage(outgoing, false, "Hello there"));

        pending.status = ChatConversation.STATUS_ACCEPTED;
        assertTrue(ChatPermissionEngine.canSendMessage(pending, false, "Great work today!"));
        assertFalse(ChatPermissionEngine.canSendMessage(pending, true, "Great work today!"));

        pending.status = ChatConversation.STATUS_DECLINED;
        assertFalse(ChatPermissionEngine.canSendMessage(pending, false, "Still trying to message"));
    }

    @Test
    public void validatesHandlesAndModeratesLinksAndUnsafeText() {
        assertNull(ChatPermissionEngine.checkRequestError("@calm_falcon_4821", "Study buddy?", Collections.emptySet()));
        assertNotNull(ChatPermissionEngine.checkRequestError("x", "", Collections.emptySet()));
        assertNotNull(ChatPermissionEngine.checkRequestError("@calm_falcon_4821", "join discord.gg/abc", Collections.emptySet()));

        Set<String> blocked = new HashSet<>();
        blocked.add("@spam_user_0001");
        assertNotNull(ChatPermissionEngine.checkRequestError("@spam_user_0001", "", blocked));

        assertTrue(ChatPermissionEngine.isSafeText("Finished 2 focus blocks today."));
        assertFalse(ChatPermissionEngine.isSafeText("check https://example.com"));
        assertFalse(ChatPermissionEngine.isSafeText("send nudes"));
    }

    @Test
    public void conversationJsonRoundTripPreservesPermissionStateAndMessages() throws Exception {
        ChatConversation c = new ChatConversation(
                "c-json", "calm_falcon_4821", ChatConversation.STATUS_ACCEPTED, false, "Hi", 2000L);
        c.messages.add(new ChatConversation.ChatMessage("m1", "@calm_falcon_4821", "Keep going!", false, 2001L));

        ChatConversation restored = ChatConversation.fromJson(c.toJson());
        assertEquals("@calm_falcon_4821", restored.peerUsername);
        assertTrue(restored.isAccepted());
        assertEquals(1, restored.messages.size());
        assertEquals("Keep going!", restored.messages.get(0).text);
    }
}

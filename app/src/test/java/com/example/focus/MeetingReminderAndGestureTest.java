package com.example.focus;

import com.example.focus.model.MeetingReminderItem;
import com.example.focus.util.GestureConfig;

import org.json.JSONObject;
import org.junit.Assert;
import org.junit.Test;

public class MeetingReminderAndGestureTest {

    @Test
    public void testGestureDefaultsAndSanitization() {
        Assert.assertEquals(GestureConfig.ACTION_OPEN_DRAWER, GestureConfig.getDefaultAction(GestureConfig.DIR_UP));
        Assert.assertEquals(GestureConfig.ACTION_NOTIFICATIONS, GestureConfig.getDefaultAction(GestureConfig.DIR_DOWN));
        Assert.assertEquals(GestureConfig.ACTION_OPEN_DIALER, GestureConfig.getDefaultAction(GestureConfig.DIR_RIGHT));
        Assert.assertEquals(GestureConfig.ACTION_OPEN_DRAWER, GestureConfig.getDefaultAction(GestureConfig.DIR_LEFT));

        Assert.assertEquals("Left → Right", GestureConfig.getDirectionTitle(GestureConfig.DIR_RIGHT));
        Assert.assertEquals("Right → Left", GestureConfig.getDirectionTitle(GestureConfig.DIR_LEFT));
        Assert.assertEquals(GestureConfig.ACTION_NONE, GestureConfig.sanitizeAction("invalid_action"));
        Assert.assertEquals(GestureConfig.ACTION_OPEN_MEETINGS, GestureConfig.sanitizeAction(GestureConfig.ACTION_OPEN_MEETINGS));
    }

    @Test
    public void testMeetingReminderTriggerAndJsonRoundTrip() throws Exception {
        long startMs = 1_700_000_000_000L;
        MeetingReminderItem item = new MeetingReminderItem(
                "m1",
                "Sprint Sync",
                startMs,
                15,
                "https://meet.example.com/abc",
                "Share blockers",
                false,
                1_699_999_000_000L
        );

        Assert.assertEquals(startMs - (15 * 60_000L), item.getTriggerTimeMs());
        Assert.assertEquals("15m before", item.getFormattedRemindBefore());
        Assert.assertFalse(item.isPastDue(startMs - 1_000L));
        Assert.assertTrue(item.isPastDue(startMs + 1_000L));

        JSONObject json = item.toJsonObject();
        MeetingReminderItem restored = MeetingReminderItem.fromJsonObject(json);
        Assert.assertEquals("m1", restored.getId());
        Assert.assertEquals("Sprint Sync", restored.getTitle());
        Assert.assertEquals(startMs, restored.getMeetingTimeMs());
        Assert.assertEquals(15, restored.getRemindBeforeMinutes());
        Assert.assertEquals("https://meet.example.com/abc", restored.getLocationOrLink());
        Assert.assertEquals("Share blockers", restored.getNotes());
        Assert.assertFalse(restored.isCompleted());
    }
}

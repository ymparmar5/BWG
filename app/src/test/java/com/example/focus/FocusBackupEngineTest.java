package com.example.focus;

import com.example.focus.engine.FocusBackupEngine;

import org.junit.Assert;
import org.junit.Test;

public class FocusBackupEngineTest {

    @Test
    public void testParseValidBackup() throws Exception {
        String json = "{"
                + "\"app\":\"Focus\","
                + "\"schemaVersion\":1,"
                + "\"exportedAt\":1766640000000,"
                + "\"journalNotes\":[{\"id\":\"j1\",\"type\":0,\"title\":\"Day 1\",\"content\":\"Good focus\",\"mood\":\"Focused\",\"pinned\":false,\"createdAt\":100,\"updatedAt\":200}],"
                + "\"todos\":[{\"id\":\"t1\",\"text\":\"Read 10 pages\",\"isCompleted\":false,\"createdAt\":100}],"
                + "\"blockProfiles\":[{\"id\":\"p1\",\"name\":\"Study\",\"targetPackages\":[\"com.instagram.android\"]}],"
                + "\"customBlockedDomains\":[\"BADEXAMPLE.NET\"],"
                + "\"homeSettings\":{\"alignment\":1,\"clockSizeSp\":44}"
                + "}";

        FocusBackupEngine.BackupData data = FocusBackupEngine.parseBackupJson(json);
        Assert.assertEquals(1, data.schemaVersion);
        Assert.assertEquals(1, data.journalNotes.size());
        Assert.assertEquals("Day 1", data.journalNotes.get(0).getTitle());
        Assert.assertEquals(1, data.todos.size());
        Assert.assertEquals("Read 10 pages", data.todos.get(0).getText());
        Assert.assertEquals(1, data.blockProfiles.size());
        Assert.assertEquals("badexample.net", data.customBlockedDomains.get(0));
        Assert.assertEquals(1, data.homeSettings.getInt("alignment"));
    }

    @Test
    public void testRejectsInvalidAppOrVersion() {
        try {
            FocusBackupEngine.parseBackupJson("{\"app\":\"OtherApp\",\"schemaVersion\":1}");
            Assert.fail("Should reject foreign backup");
        } catch (Exception ignored) {}

        try {
            FocusBackupEngine.parseBackupJson("{\"app\":\"Focus\",\"schemaVersion\":99}");
            Assert.fail("Should reject future schema version");
        } catch (Exception ignored) {}

        try {
            FocusBackupEngine.parseBackupJson("  ");
            Assert.fail("Should reject empty backup");
        } catch (Exception ignored) {}
    }
}

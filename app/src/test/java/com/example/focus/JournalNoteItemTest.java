package com.example.focus;

import com.example.focus.model.JournalNoteItem;

import org.json.JSONObject;
import org.junit.Assert;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class JournalNoteItemTest {

    @Test
    public void testJsonRoundTrip() throws Exception {
        JournalNoteItem orig = new JournalNoteItem(
                "j-1",
                JournalNoteItem.TYPE_JOURNAL,
                "Morning Focus",
                "Plan deep work block before opening messages.",
                "Focused",
                true,
                1000L,
                2000L
        );

        JSONObject json = orig.toJsonObject();
        JournalNoteItem parsed = JournalNoteItem.fromJsonObject(json);

        Assert.assertEquals("j-1", parsed.getId());
        Assert.assertTrue(parsed.isJournal());
        Assert.assertEquals("Morning Focus", parsed.getTitle());
        Assert.assertEquals("Plan deep work block before opening messages.", parsed.getContent());
        Assert.assertEquals("Focused", parsed.getMood());
        Assert.assertTrue(parsed.isPinned());
        Assert.assertEquals(1000L, parsed.getCreatedAt());
        Assert.assertEquals(2000L, parsed.getUpdatedAt());
    }

    @Test
    public void testFilterAndSortPinnedFirstAndByType() {
        JournalNoteItem j1 = new JournalNoteItem("1", JournalNoteItem.TYPE_JOURNAL, "Day 1", "Deep work", "Calm", false, 100, 300);
        JournalNoteItem n1 = new JournalNoteItem("2", JournalNoteItem.TYPE_NOTE, "Books", "Meditations", "", false, 100, 500);
        JournalNoteItem n2 = new JournalNoteItem("3", JournalNoteItem.TYPE_NOTE, "Goals", "Ship v1", "", true, 100, 200);
        JournalNoteItem n3 = new JournalNoteItem("4", JournalNoteItem.TYPE_NOTE, "Groceries", "Oats", "", false, 100, 100);

        List<JournalNoteItem> notes = JournalNoteItem.filterAndSort(Arrays.asList(j1, n1, n2, n3), JournalNoteItem.TYPE_NOTE, "");
        Assert.assertEquals(3, notes.size());
        Assert.assertEquals("3", notes.get(0).getId()); // pinned first
        Assert.assertEquals("2", notes.get(1).getId()); // newest unpinned next
        Assert.assertEquals("4", notes.get(2).getId());

        List<JournalNoteItem> searched = JournalNoteItem.filterAndSort(Arrays.asList(j1, n1, n2, n3), JournalNoteItem.TYPE_NOTE, "meditations");
        Assert.assertEquals(1, searched.size());
        Assert.assertEquals("2", searched.get(0).getId());
    }
}

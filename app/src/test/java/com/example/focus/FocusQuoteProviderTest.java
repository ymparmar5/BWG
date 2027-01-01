package com.example.focus;

import com.example.focus.engine.FocusQuoteProvider;
import com.example.focus.model.FocusQuote;

import org.junit.Assert;
import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class FocusQuoteProviderTest {

    @Test
    public void testAllQuotesHaveRequiredFields() {
        List<FocusQuote> quotes = FocusQuoteProvider.getAllQuotes();
        Assert.assertEquals("Should contain about 1,000 quotes", 1000, quotes.size());

        Set<String> authors = new HashSet<>();
        Set<String> categories = new HashSet<>();
        Set<String> quoteTexts = new HashSet<>();
        for (FocusQuote q : quotes) {
            Assert.assertNotNull(q.getText());
            Assert.assertFalse(q.getText().trim().isEmpty());
            quoteTexts.add(q.getText());
            Assert.assertNotNull(q.getAuthor());
            Assert.assertFalse(q.getAuthor().trim().isEmpty());
            Assert.assertNotNull(q.getRole());
            Assert.assertFalse(q.getRole().trim().isEmpty());
            Assert.assertNotNull(q.getCategory());
            Assert.assertTrue(q.getAttribution().contains(q.getAuthor()));
            authors.add(q.getAuthor());
            categories.add(q.getCategory());
        }
        Assert.assertEquals("Quote text should be unique", quotes.size(), quoteTexts.size());
        Assert.assertTrue(categories.contains(FocusQuote.CATEGORY_PROCRASTINATION));
        Assert.assertTrue(categories.contains(FocusQuote.CATEGORY_TIME));
        Assert.assertTrue(categories.contains(FocusQuote.CATEGORY_FOCUS));
        Assert.assertTrue("Should cover many thinkers/philosophers/conquerors", authors.size() >= 15);
    }

    @Test
    public void testNextQuoteIndexNeverRepeatsBackToBack() {
        int size = FocusQuoteProvider.getAllQuotes().size();
        int last = 0;
        for (int i = 0; i < 50; i++) {
            int next = FocusQuoteProvider.getNextQuoteIndex(last, size);
            Assert.assertTrue(next >= 0 && next < size);
            Assert.assertNotEquals("Should not repeat same quote consecutively", last, next);
            last = next;
        }
    }
}

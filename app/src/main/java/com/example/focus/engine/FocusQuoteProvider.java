package com.example.focus.engine;

import com.example.focus.data.FocusPreferences;
import com.example.focus.model.FocusQuote;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class FocusQuoteProvider {

    private static final List<FocusQuote> QUOTES = Collections.unmodifiableList(Arrays.asList(
            // Philosophers & Stoics
            new FocusQuote(
                    "It is not that we have a short time to live, but that we waste a lot of it.",
                    "Seneca",
                    "Stoic Philosopher",
                    FocusQuote.CATEGORY_TIME
            ),
            new FocusQuote(
                    "While we are postponing, life speeds by.",
                    "Seneca",
                    "Stoic Philosopher",
                    FocusQuote.CATEGORY_PROCRASTINATION
            ),
            new FocusQuote(
                    "Begin at once to live, and count each separate day as a separate life.",
                    "Seneca",
                    "Stoic Philosopher",
                    FocusQuote.CATEGORY_TIME
            ),
            new FocusQuote(
                    "You could leave life right now. Let that determine what you do and say and think.",
                    "Marcus Aurelius",
                    "Roman Emperor & Philosopher",
                    FocusQuote.CATEGORY_TIME
            ),
            new FocusQuote(
                    "Concentrate every minute like a Roman on doing what's in front of you with precise and genuine seriousness.",
                    "Marcus Aurelius",
                    "Roman Emperor & Philosopher",
                    FocusQuote.CATEGORY_FOCUS
            ),
            new FocusQuote(
                    "Waste no more time arguing about what a good man should be. Be one.",
                    "Marcus Aurelius",
                    "Roman Emperor & Philosopher",
                    FocusQuote.CATEGORY_PROCRASTINATION
            ),
            new FocusQuote(
                    "Confine yourself to the present.",
                    "Marcus Aurelius",
                    "Roman Emperor & Philosopher",
                    FocusQuote.CATEGORY_FOCUS
            ),
            new FocusQuote(
                    "How long are you going to wait before you demand the best for yourself?",
                    "Epictetus",
                    "Stoic Philosopher",
                    FocusQuote.CATEGORY_PROCRASTINATION
            ),
            new FocusQuote(
                    "First say to yourself what you would be; and then do what you have to do.",
                    "Epictetus",
                    "Stoic Philosopher",
                    FocusQuote.CATEGORY_FOCUS
            ),
            new FocusQuote(
                    "Well begun is half done.",
                    "Aristotle",
                    "Greek Philosopher",
                    FocusQuote.CATEGORY_PROCRASTINATION
            ),
            new FocusQuote(
                    "The beginning is the most important part of the work.",
                    "Plato",
                    "Greek Philosopher",
                    FocusQuote.CATEGORY_PROCRASTINATION
            ),
            new FocusQuote(
                    "It does not matter how slowly you go as long as you do not stop.",
                    "Confucius",
                    "Philosopher",
                    FocusQuote.CATEGORY_FOCUS
            ),
            new FocusQuote(
                    "A journey of a thousand miles begins with a single step.",
                    "Lao Tzu",
                    "Philosopher",
                    FocusQuote.CATEGORY_PROCRASTINATION
            ),
            new FocusQuote(
                    "All of humanity's problems stem from man's inability to sit quietly in a room alone.",
                    "Blaise Pascal",
                    "Philosopher & Mathematician",
                    FocusQuote.CATEGORY_FOCUS
            ),

            // Conquerors & Strategists
            new FocusQuote(
                    "Space I can recover, time never.",
                    "Napoleon Bonaparte",
                    "Conqueror & Emperor",
                    FocusQuote.CATEGORY_TIME
            ),
            new FocusQuote(
                    "Take time to deliberate, but when the time for action has arrived, stop thinking and go in.",
                    "Napoleon Bonaparte",
                    "Conqueror & Emperor",
                    FocusQuote.CATEGORY_PROCRASTINATION
            ),
            new FocusQuote(
                    "There is nothing impossible to him who will try.",
                    "Alexander the Great",
                    "Conqueror",
                    FocusQuote.CATEGORY_FOCUS
            ),
            new FocusQuote(
                    "Opportunities multiply as they are seized.",
                    "Sun Tzu",
                    "General & Strategist",
                    FocusQuote.CATEGORY_PROCRASTINATION
            ),
            new FocusQuote(
                    "Speed is the essence of war.",
                    "Sun Tzu",
                    "General & Strategist",
                    FocusQuote.CATEGORY_TIME
            ),
            new FocusQuote(
                    "Do nothing which is of no use.",
                    "Miyamoto Musashi",
                    "Samurai & Strategist",
                    FocusQuote.CATEGORY_FOCUS
            ),

            // Great Personalities, Thinkers & Leaders
            new FocusQuote(
                    "You may delay, but time will not.",
                    "Benjamin Franklin",
                    "Statesman & Polymath",
                    FocusQuote.CATEGORY_PROCRASTINATION
            ),
            new FocusQuote(
                    "Lost time is never found again.",
                    "Benjamin Franklin",
                    "Statesman & Polymath",
                    FocusQuote.CATEGORY_TIME
            ),
            new FocusQuote(
                    "Determine never to be idle. No person will have occasion to complain of the want of time who never loses any.",
                    "Thomas Jefferson",
                    "Statesman & Thinker",
                    FocusQuote.CATEGORY_TIME
            ),
            new FocusQuote(
                    "You cannot escape the responsibility of tomorrow by evading it today.",
                    "Abraham Lincoln",
                    "U.S. President",
                    FocusQuote.CATEGORY_PROCRASTINATION
            ),
            new FocusQuote(
                    "Iron rusts from disuse; water loses its purity from stagnation; even so does inaction sap the vigors of the mind.",
                    "Leonardo da Vinci",
                    "Polymath & Inventor",
                    FocusQuote.CATEGORY_PROCRASTINATION
            ),
            new FocusQuote(
                    "A man who dares to waste one hour of time has not discovered the value of life.",
                    "Charles Darwin",
                    "Naturalist & Scientist",
                    FocusQuote.CATEGORY_TIME
            ),
            new FocusQuote(
                    "Concentrate all your thoughts upon the work at hand. The sun's rays do not burn until brought to a focus.",
                    "Alexander Graham Bell",
                    "Inventor & Scientist",
                    FocusQuote.CATEGORY_FOCUS
            ),
            new FocusQuote(
                    "Take up one idea. Make that one idea your life.",
                    "Swami Vivekananda",
                    "Philosopher & Thinker",
                    FocusQuote.CATEGORY_FOCUS
            ),
            new FocusQuote(
                    "Arise, awake, and stop not till the goal is reached.",
                    "Swami Vivekananda",
                    "Philosopher & Thinker",
                    FocusQuote.CATEGORY_PROCRASTINATION
            ),
            new FocusQuote(
                    "The successful warrior is the average man, with laser-like focus.",
                    "Bruce Lee",
                    "Martial Artist & Philosopher",
                    FocusQuote.CATEGORY_FOCUS
            ),
            new FocusQuote(
                    "If you spend too much time thinking about a thing, you'll never get it done.",
                    "Bruce Lee",
                    "Martial Artist & Philosopher",
                    FocusQuote.CATEGORY_PROCRASTINATION
            ),
            new FocusQuote(
                    "The art of being wise is the art of knowing what to overlook.",
                    "William James",
                    "Philosopher & Psychologist",
                    FocusQuote.CATEGORY_FOCUS
            ),
            new FocusQuote(
                    "Do what you can, with what you have, where you are.",
                    "Theodore Roosevelt",
                    "U.S. President",
                    FocusQuote.CATEGORY_PROCRASTINATION
            ),
            new FocusQuote(
                    "Continuous effort — not strength or intelligence — is the key to unlocking our potential.",
                    "Winston Churchill",
                    "Statesman & Leader",
                    FocusQuote.CATEGORY_FOCUS
            )
    ));

    private static final Random RANDOM = new Random();

    public static List<FocusQuote> getAllQuotes() {
        return QUOTES;
    }

    public static FocusQuote getQuoteAt(int index) {
        int size = QUOTES.size();
        int safe = ((index % size) + size) % size;
        return QUOTES.get(safe);
    }

    public static int getNextQuoteIndex(int lastIndex, int size) {
        if (size <= 1) return 0;
        if (lastIndex < 0) {
            return RANDOM.nextInt(size);
        }
        int step = 1 + RANDOM.nextInt(size - 1);
        return (lastIndex + step) % size;
    }

    public static FocusQuote getNextQuote(FocusPreferences prefs) {
        int size = QUOTES.size();
        int lastIdx = prefs != null ? prefs.getLastQuoteIndex() : -1;
        int nextIdx = getNextQuoteIndex(lastIdx, size);
        if (prefs != null) {
            prefs.setLastQuoteIndex(nextIdx);
        }
        return QUOTES.get(nextIdx);
    }

    public static FocusQuote getNextSequentialQuote(FocusPreferences prefs) {
        int size = QUOTES.size();
        int lastIdx = prefs != null ? prefs.getLastQuoteIndex() : -1;
        int nextIdx = (lastIdx + 1) % size;
        if (prefs != null) {
            prefs.setLastQuoteIndex(nextIdx);
        }
        return QUOTES.get(nextIdx);
    }
}

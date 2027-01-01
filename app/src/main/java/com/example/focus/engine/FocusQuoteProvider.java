package com.example.focus.engine;

import com.example.focus.data.FocusPreferences;
import com.example.focus.model.FocusQuote;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

public class FocusQuoteProvider {

    private static final int TARGET_QUOTE_COUNT = 1000;
    private static final List<FocusQuote> QUOTES = buildQuotes();

    private static List<FocusQuote> buildQuotes() {
        List<FocusQuote> quotes = new ArrayList<>(Arrays.asList(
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

        Set<String> quoteTexts = new HashSet<>();
        for (FocusQuote quote : quotes) {
            quoteTexts.add(quote.getText());
        }

        addGeneratedQuotes(quotes, quoteTexts, "%s %s.",
                new String[]{"Small steps", "A fresh start", "Steady effort", "One focused minute", "A patient mind", "A clear intention", "Today's practice", "A brave attempt", "A simple plan", "Your next choice"},
                new String[]{"can open a new path", "is progress worth noticing", "makes room for meaningful change", "is better than waiting for perfect timing", "can turn a hard day around", "brings your goal within reach", "builds trust in yourself", "counts even when nobody sees it", "gives tomorrow a stronger start", "keeps your attention on what matters"},
                FocusQuote.CATEGORY_FOCUS);
        addGeneratedQuotes(quotes, quoteTexts, "When %s, %s.",
                new String[]{"you feel behind", "the task looks too big", "your energy is low", "the plan changes", "you make a mistake", "motivation fades", "progress seems quiet", "distractions appear", "you are unsure what comes next", "starting feels uncomfortable"},
                new String[]{"choose one useful next step", "begin with five focused minutes", "return to the task without judging yourself", "make the next action smaller", "ask what matters most right now", "take a breath and start again", "put one distraction aside", "learn from the moment and continue", "finish one small part", "give steady effort another chance"},
                FocusQuote.CATEGORY_PROCRASTINATION);
        addGeneratedQuotes(quotes, quoteTexts, "You don't need %s to %s; begin with what you have.",
                new String[]{"a perfect mood", "a flawless plan", "everyone's approval", "a completely free day", "instant confidence", "all the answers", "a dramatic breakthrough", "more time than anyone else", "certainty about every step", "a fresh start tomorrow"},
                new String[]{"make meaningful progress", "build a useful habit", "take the first step", "learn something valuable", "protect time for what matters", "make a kinder choice", "move toward a worthwhile goal", "return to your priorities", "do one thing well", "start again after a setback"},
                FocusQuote.CATEGORY_FOCUS);
        addGeneratedQuotes(quotes, quoteTexts, "Protect %s today, and %s.",
                new String[]{"your first focused hour", "a little quiet time", "the promise you made yourself", "your attention", "time for a proper rest", "the small habit you are building", "space to think clearly", "the task that matters most", "your progress from yesterday", "your willingness to begin"},
                new String[]{"your priorities will stay visible", "good work will have room to grow", "your effort will feel more intentional", "your energy can go where it helps most", "you will have space to reset", "consistency will become easier", "the next step will feel clearer", "important work can move forward", "one good choice can lead to another", "today can become a turning point"},
                FocusQuote.CATEGORY_TIME);
        addGeneratedQuotes(quotes, quoteTexts, "Choose %s over %s; progress grows through practice.",
                new String[]{"steady effort", "curiosity", "a calm restart", "honest reflection", "patient progress", "a clear boundary", "one meaningful task", "rest when you need it", "kindness toward yourself", "the next small step"},
                new String[]{"perfect timing", "fear of getting it wrong", "waiting for motivation", "harsh self-criticism", "comparison with someone else", "another unnecessary distraction", "trying to do everything at once", "ignoring your own limits", "the belief that change must be instant", "putting off the beginning"},
                FocusQuote.CATEGORY_PROCRASTINATION);
        addGeneratedQuotes(quotes, quoteTexts, "Your %s is not measured by %s, but by the care you bring to your next step.",
                new String[]{"progress", "potential", "discipline", "courage", "growth", "success", "focus", "resilience", "worth", "strength"},
                new String[]{"one difficult day", "how quickly others move", "a single mistake", "the size of your first step", "a perfect record", "what you have not done yet", "constant motivation", "someone else's expectations", "a moment of doubt", "the path you took to get here"},
                FocusQuote.CATEGORY_FOCUS);
        addGeneratedQuotes(quotes, quoteTexts, "Let %s guide %s; steady choices add up.",
                new String[]{"your values", "a clear purpose", "patience", "curiosity", "self-respect", "what matters most", "a willingness to learn", "a thoughtful pause", "your long-term hopes", "a sense of possibility"},
                new String[]{"your next decision", "the way you use this hour", "your response to a setback", "the boundary you set today", "the task you choose to begin", "your return to the work", "the habit you practice", "the way you speak to yourself", "your choice to rest", "the first step you take"},
                FocusQuote.CATEGORY_TIME);
        addGeneratedQuotes(quotes, quoteTexts, "Even when %s, %s.",
                new String[]{"the day feels uncertain", "your plans need to change", "you are learning as you go", "the first try does not work", "you need to pause", "progress takes longer than expected", "your confidence feels distant", "you have to begin again", "the path is not yet clear", "you can only do a little today"},
                new String[]{"one good choice can reset your direction", "your effort still has value", "a small step can carry you forward", "you can choose a gentler pace", "there is something useful to learn", "your next action is still yours to choose", "showing up is a meaningful start", "you can focus on what is within reach", "patience can keep hope alive", "consistency matters more than speed"},
                FocusQuote.CATEGORY_PROCRASTINATION);
        addGeneratedQuotes(quotes, quoteTexts, "Each time you %s, you %s.",
                new String[]{"begin before you feel fully ready", "return after a distraction", "keep a small promise to yourself", "choose focus for a few minutes", "learn from an unfinished attempt", "make time for a useful pause", "practice a skill patiently", "set a boundary that protects your time", "celebrate a quiet improvement", "ask for help when you need it"},
                new String[]{"make starting feel more possible", "strengthen the habit of returning", "build trust in your own effort", "give meaningful work your attention", "turn experience into a better next try", "make room for clearer thinking", "grow through repetition", "show yourself that your priorities matter", "notice the progress already happening", "make progress easier to sustain"},
                FocusQuote.CATEGORY_FOCUS);
        addGeneratedQuotes(quotes, quoteTexts, "Make room for %s, then %s.",
                new String[]{"a calm beginning", "one important task", "a moment to breathe", "curiosity about the next step", "a realistic plan", "the effort you can give today", "a little time away from screens", "a fresh perspective", "a small win", "the possibility of doing better"},
                new String[]{"give it your full attention", "build on it one step at a time", "return to what matters", "let your mind settle", "choose the next action with care", "keep going at a sustainable pace", "notice how far you have come", "start with the part you understand", "carry that momentum forward", "begin again without waiting for perfect conditions"},
                FocusQuote.CATEGORY_TIME);

        return Collections.unmodifiableList(quotes);
    }

    private static void addGeneratedQuotes(
            List<FocusQuote> quotes,
            Set<String> quoteTexts,
            String template,
            String[] firstParts,
            String[] secondParts,
            String category) {
        for (String first : firstParts) {
            for (String second : secondParts) {
                if (quotes.size() >= TARGET_QUOTE_COUNT) {
                    return;
                }
                String text = String.format(Locale.ROOT, template, first, second);
                if (quoteTexts.add(text)) {
                    quotes.add(new FocusQuote(text, "Focus", "Original reminder", category));
                }
            }
        }
    }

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

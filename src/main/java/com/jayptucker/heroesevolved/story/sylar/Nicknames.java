package com.jayptucker.heroesevolved.story.sylar;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * What a friend calls you: the short name people really use in chat, never the whole username (Trello #241: "888noah888"
 * is "noah", "EgglessEggSalad" is "egg"). Sylar wearing a friend's face says it, so he sounds like them.
 *
 * <p>How: the decoration comes off the ends (digits, underscores, an "xX ... Xx"), the rest splits into words at
 * underscores, dots, digits and capital letters, filler words go ("The", "Real", "Mr", "YT"), and the first word left is
 * the name. A word of five letters or fewer is kept whole; a longer one is cut after its first syllable (the vowels, then
 * all but the last consonant before the next vowel: Egg-less, Chris-topher, Tech-noblade, Jon-athan), taking another
 * syllable while it is shorter than three letters (A-l → Alex).</p>
 */
public final class Nicknames {
    private static final Set<String> FILLER = Set.of("the", "its", "im", "iam", "mr", "mrs", "ms", "dr", "sir", "real", "official",
            "yt", "ttv", "tv", "mc", "xx", "x", "i", "a", "captain", "lord", "king", "queen", "not", "just", "da");
    private static final int KEEP_WHOLE = 5, SHORTEST = 3;

    private Nicknames() {}

    /** The short name for {@code username}, lower case. Never empty for a non-empty name. */
    public static String of(String username) {
        if (username == null || username.isBlank()) return "";
        String core = undecorate(username.trim());
        List<String> words = words(core);
        String word = null;
        for (String w : words) if (!FILLER.contains(w.toLowerCase(Locale.ROOT))) { word = w; break; }
        if (word == null && !words.isEmpty()) word = words.getFirst();
        if (word == null || word.isEmpty()) return username.toLowerCase(Locale.ROOT);
        String lower = word.toLowerCase(Locale.ROOT);
        if (lower.length() <= KEEP_WHOLE) return lower;
        String cut = syllables(lower);
        return cut.length() >= 2 ? cut : lower;
    }

    /** "xX_Slayer_Xx" → "Slayer", "888noah888" → "noah", "jeb_" → "jeb". */
    static String undecorate(String name) {
        String s = name;
        for (boolean changed = true; changed; ) {
            changed = false;
            String before = s;
            s = s.replaceAll("^[\\d_.\\-]+", "").replaceAll("[\\d_.\\-]+$", "");
            if (s.length() > 4 && s.matches("(?i)^xx.*xx$")) s = s.substring(2, s.length() - 2);
            else if (s.length() > 3 && s.startsWith("xX")) s = s.substring(2);
            else if (s.length() > 3 && s.endsWith("Xx")) s = s.substring(0, s.length() - 2);
            if (!s.equals(before) && !s.isEmpty()) changed = true;
            if (s.isEmpty()) return before;
        }
        return s;
    }

    /** Splits at underscores, dots, dashes, digits and case changes: "TheRealJohn" → The, Real, John; "JSONGuy" → JSON, Guy. */
    static List<String> words(String s) {
        List<String> out = new ArrayList<>();
        StringBuilder word = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!Character.isLetter(c)) { flush(out, word); continue; }
            if (word.length() > 0) {
                char prev = word.charAt(word.length() - 1);
                boolean upper = Character.isUpperCase(c);
                boolean nextLower = i + 1 < s.length() && Character.isLowerCase(s.charAt(i + 1));
                // a lower letter then a capital (johnSmith), or the last capital of a run before lower ones (JSONGuy)
                if (upper && (Character.isLowerCase(prev) || Character.isUpperCase(prev) && nextLower)) flush(out, word);
            }
            word.append(c);
        }
        flush(out, word);
        return out;
    }

    private static void flush(List<String> out, StringBuilder word) {
        if (word.length() > 0) out.add(word.toString());
        word.setLength(0);
    }

    private static boolean vowel(String s, int i) {
        char c = s.charAt(i);
        if ("aeiou".indexOf(c) >= 0) return true;
        // y is a vowel after a consonant or at the end (ryan, sky), not leading a word (yasmin)
        return c == 'y' && i > 0;
    }

    /** The first syllable(s) of a lower-case word, at least {@link #SHORTEST} letters if the word has them. */
    static String syllables(String w) {
        int i = 0, n = w.length();
        while (true) {
            while (i < n && !vowel(w, i)) i++;           // the onset (or the next syllable's onset)
            if (i >= n) return w;
            while (i < n && vowel(w, i)) i++;            // the vowels
            int cluster = i;
            while (cluster < n && !vowel(w, cluster)) cluster++;
            if (cluster >= n) return w;                  // nothing after it: the whole word is one syllable
            int consonants = cluster - i;
            i += consonants >= 2 ? consonants - 1 : consonants;
            if (i >= SHORTEST) return w.substring(0, i);
        }
    }
}

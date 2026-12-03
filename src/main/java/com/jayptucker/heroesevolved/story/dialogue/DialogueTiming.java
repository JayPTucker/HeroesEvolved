package com.jayptucker.heroesevolved.story.dialogue;

/**
 * How fast a dialogue box types its text, shared by the server and the box ({@code gui/screen/DialogueScreen}), so a
 * story beat can land exactly as the line being typed reaches its last letter (Guynorman's fireworks story is cut off by
 * the light as its dash appears). About 30 letters a second, with a breath after each sentence and a shorter one at a
 * comma or a dash.
 */
public final class DialogueTiming {
    /** Letters typed per tick. */
    public static final float LETTERS_PER_TICK = 1.5F;
    /** The pause after a sentence ends, and after a comma, a dash or an ellipsis, in ticks. */
    static final float SENTENCE = 6, COMMA = 2.5F, DASH = 3;

    private DialogueTiming() {}

    /** The breath taken after letter {@code i} of {@code text} appears (none after the last). */
    static float pause(String text, int i) {
        if (i >= text.length() - 1) return 0;
        char c = text.charAt(i), next = text.charAt(i + 1);
        if (next != ' ') return 0;
        if (c == '.' || c == '!' || c == '?') return SENTENCE;
        if (c == ',' || c == ';' || c == ':') return COMMA;
        if (c == '—') return DASH;
        return 0;
    }

    /** How long the whole of {@code text} takes to type, in ticks. */
    public static int ticks(String text) {
        float t = 0;
        for (int i = 0; i < text.length(); i++) t += 1 / LETTERS_PER_TICK + pause(text, i);
        return (int) Math.ceil(t);
    }

    /** How many letters of {@code text} are typed {@code ticks} after it began. */
    public static int shown(String text, float ticks) {
        float t = 0;
        for (int i = 0; i < text.length(); i++) {
            t += 1 / LETTERS_PER_TICK;
            if (t > ticks) return i;
            t += pause(text, i);
        }
        return text.length();
    }
}

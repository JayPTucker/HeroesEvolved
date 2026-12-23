package com.jayptucker.heroesevolved.story.dialogue;

import java.util.ArrayList;
import java.util.List;

/** For the tests of other packages: what a conversation says, without holding it. */
public final class DialogueTestSupport {
    private DialogueTestSupport() {}

    /** Every line of {@code s} in order, and after each question what each of its replies leads to. What happens between lines doesn't; and a reply that comes round to itself is followed once. */
    public static List<String> lines(Dialogue.Script s) { List<String> out = new ArrayList<>(); read(s, 0, out, List.of()); return out; }
    private static void read(Dialogue.Script s, int deep, List<String> out, List<String> way) {
        if (deep > 24) throw new IllegalStateException("A menu with no end: " + out.getLast());
        for (Dialogue.Page p : List.copyOf(s.pages)) {
            if (p.text() != null) out.add(p.text().getString());
            for (Dialogue.Option o : p.options()) {
                out.add(o.label());
                if (o.label().equals(Dialogue.MORE) || o.label().equals(Dialogue.BACK) || way.contains(o.label())) continue;
                Dialogue.Script then = new Dialogue.Script();
                o.then().accept(then);
                List<String> on = new ArrayList<>(way);
                on.add(o.label());
                read(then, deep + 1, out, on);
            }
        }
    }

    /** What {@code s} opens with: for one that ends in a menu which comes back to itself. */
    public static String first(Dialogue.Script s) { return s.pages.getFirst().text().getString(); }

    /** Runs what happens on each page of {@code s} as if it were shown, one after another; replies are not picked. */
    public static void play(Dialogue.Script s) { for (Dialogue.Page p : List.copyOf(s.pages)) if (p.onShow() != null) p.onShow().run(); }

    /** The name over the box on the page now showing in {@code talk}, whose entity it draws, and how it sounds. */
    public static String speaking(Dialogue.Talk talk) { return talk.name.getString() + "/" + talk.portrait + "/" + talk.voice; }
}

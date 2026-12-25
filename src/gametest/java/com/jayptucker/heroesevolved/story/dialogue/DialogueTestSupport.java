package com.jayptucker.heroesevolved.story.dialogue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** For the tests of other packages: what a conversation says, without holding it. */
public final class DialogueTestSupport {
    private DialogueTestSupport() {}

    /**
     * Every line of {@code s} in order, and after each question what each of its replies leads to. What happens between lines doesn't. A
     * reply that comes round to itself is followed once, and so is the same reply to the same question however it is come to (a menu
     * that is never used up, {@code reborn/PeterLand}, has more ways through it than anybody could walk).
     */
    public static List<String> lines(Dialogue.Script s) { List<String> out = new ArrayList<>(); read(s, 0, out, List.of(), new HashSet<>()); return out; }
    private static void read(Dialogue.Script s, int deep, List<String> out, List<String> way, Set<String> been) {
        if (deep > 80) throw new IllegalStateException("A menu with no end: " + out.getLast());
        for (Dialogue.Page p : List.copyOf(s.pages)) {
            if (p.text() != null) out.add(p.text().getString());
            List<String> all = p.options().stream().map(Dialogue.Option::label).toList();
            for (Dialogue.Option o : p.options()) {
                out.add(o.label());
                if (o.label().equals(Dialogue.BACK) || way.contains(o.label()) || !been.add((p.text() == null ? "" : p.text().getString()) + all + o.label())) continue;
                Dialogue.Script then = new Dialogue.Script();
                o.then().accept(then);
                List<String> on = new ArrayList<>(way);
                on.add(o.label());
                read(then, deep + 1, out, on, been);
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

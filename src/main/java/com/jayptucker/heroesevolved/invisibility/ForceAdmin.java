package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.server.level.ServerPlayer;

/** The admin console's Invisibility row: what's standing that nobody can see, Nobody Here, and all of it found. */
public final class ForceAdmin {
    public static final String[] STARTS = {"Selected: nobody can find anything of theirs", "Selected: a wall in front of them", "Selected: everything of theirs is found"};
    private ForceAdmin() {}
    public static boolean active() { return !Panes.standing().isEmpty(); }
    public static String status() {
        int n = Panes.standing().size(); long clear = Panes.standing().stream().filter(Pane::clear).count();
        return n == 0 ? "Nothing's standing anywhere." : n + (n == 1 ? " pane standing, " : " panes standing, ") + clear + " of them not found yet.";
    }
    public static String start(ServerPlayer target, int variant) {
        if (target == null) return "Select an online player.";
        String name = target.getName().getString();
        if (!NewPowers.wields(target, ModAbilities.INVISIBILITY_ID)) return name + " hasn't got Invisibility: give it to them first.";
        return switch (variant) {
            case 0 -> Panes.PANES.surge(target, true) ? name + ": Nobody Here, for 8 seconds. Then everyone sees them." : name + " already has it, or is still shining.";
            case 1 -> ForceMoves.press(target, ForceMoves.Move.LENS, com.jayptucker.heroesevolved.newpower.Press.SNEAK) ? name + " has a wall in front of them. It waits 20 seconds." : name + " can't put one there.";
            default -> {
                var theirs = Panes.theirs(target);
                for (Pane q : theirs) q.found.all(Panes.now(target));
                InvisibilityService.addExposure(target, 100);
                yield theirs.size() + (theirs.size() == 1 ? " pane" : " panes") + " of theirs found, and so are they.";
            }
        };
    }
    public static String reset() {
        int n = 0;
        for (Pane q : java.util.List.copyOf(Panes.standing())) { Panes.end(q, com.jayptucker.heroesevolved.network.PanePayload.GONE); n++; }
        return "Took down " + n + (n == 1 ? " pane." : " panes.");
    }
}

package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** The admin console's Sonic Resonance row: what's sounding, everything somebody's sung again, and all of it stopped. */
public final class SonicAdmin {
    public static final String[] STARTS = {"Selected: everything they've sung sounds again (Encore)", "Selected: two notes in front of them, so they cross", "Selected: a hum, for whatever's near to walk to"};
    private SonicAdmin() {}
    public static boolean active() { return Notes.any() || !Walls.standing().isEmpty(); }
    public static String status() {
        int n = Notes.sounding(), w = Walls.standing().size();
        return n == 0 && w == 0 ? "Nothing's sounding anywhere." : n + (n == 1 ? " note sounding, " : " notes sounding, ") + w + (w == 1 ? " wall of sound up." : " walls of sound up.");
    }
    public static String start(ServerPlayer target, int variant) {
        if (target == null) return "Select an online player.";
        String name = target.getName().getString();
        if (!NewPowers.wields(target, ModAbilities.SONIC_RESONANCE_ID)) return name + " hasn't got Sonic Resonance: give it to them first.";
        Vec3 way = SonicMoves.forward(target), side = new Vec3(-way.z, 0, way.x), on = target.position().add(way.scale(6)).add(0, 1, 0);
        return switch (variant) {
            case 0 -> Notes.NOTES.surge(target, true) ? name + ": Encore, for 8 seconds. Then they've no voice for a bit." : name + " already has it, or is still hoarse.";
            case 1 -> { Notes.sing(target, on.add(side.scale(3))); Notes.sing(target, on.add(side.scale(-3))); yield name + " has two notes up. Where their rings cross, it breaks."; }
            default -> { Notes.put(new Note(target, Note.Kind.HUM, on, SonicGeometry.SUNG)); yield name + " has left a hum. It lasts 8 seconds."; }
        };
    }
    public static String reset() {
        int n = Notes.silence(), w = Walls.standing().size();
        Walls.takeDown();
        return "Stopped " + n + (n == 1 ? " note and " : " notes and ") + w + (w == 1 ? " wall." : " walls.");
    }
}

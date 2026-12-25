package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.gifted.MobCircuit;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** The console's Electrokinesis row: whose lines are open, and what an admin can hand somebody to try it with. */
public final class ElectroAdmin {
    public static final String[] STARTS = {"Selected: every rung home", "Selected: Arc Flash ready", "Every foe within 12 blocks on selected's line", "Mend selected's fuse"};

    private ElectroAdmin() {}

    public static boolean active() { return Circuit.all().stream().anyMatch(c -> !posts(c).isEmpty()) || MobCircuit.lines() > 0; }

    public static String status(MinecraftServer server) {
        int lines = 0, posts = 0, fuses = 0;
        for (Circuit c : Circuit.all()) if (!posts(c).isEmpty()) { lines++; posts += posts(c).size(); }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (Rungs.RUNGS.spent(p)) fuses++;
        int gifted = MobCircuit.lines();
        return (lines == 0 && gifted == 0 ? "No line is open." : lines + " player line(s) open with " + posts + " on them, and " + gifted + " held by gifted mobs.")
                + (fuses > 0 ? " " + fuses + " blown fuse(s)." : "");
    }
    private static java.util.List<Circuit.Post> posts(Circuit c) { return Circuit.posts(c.p); }

    public static String start(ServerPlayer target, int variant) {
        if (target == null) return "Select an online player.";
        String name = target.getName().getString();
        if (!NewPowers.wields(target, ModAbilities.ELECTROKINESIS_ID)) return name + " hasn't got Electrokinesis: give it to them first.";
        switch (variant) {
            case 0 -> { Rungs.RUNGS.jumpStart(target); Rungs.RUNGS.fill(target); return name + " has every rung at home."; }
            case 1 -> { Rungs.RUNGS.jumpStart(target); Rungs.RUNGS.glow(target, 1); Rungs.RUNGS.sync(target, true);
                return name + "'s Arc Flash is ready: they press Chain Lightning and Ball Lightning at once."; }
            case 2 -> {
                int n = 0;
                for (LivingEntity foe : Circuit.within(target, target.position(), 12)) if (Circuit.link(target, foe, 1, true)) n++;
                return n == 0 ? "No foe of " + name + "'s within 12 blocks." : n + " foe(s) on " + name + "'s line. Dead Short closes it.";
            }
            default -> { Rungs.RUNGS.jumpStart(target); return name + "'s fuse is mended."; }
        }
    }

    /** Every line let go, the players' and the gifted mobs', with nobody struck; every rung goes home. */
    public static String reset() {
        int n = 0;
        for (Circuit c : Circuit.all()) if (!posts(c).isEmpty()) { c.clear(true); n++; }
        return "Let go of " + (n + MobCircuit.dropAll()) + " line(s). Nobody was struck.";
    }
}

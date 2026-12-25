package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/** Duplication in the admin console: how many of whom there are, two things to test it with, and folding everybody home. */
public final class DuplicationAdmin {
    private DuplicationAdmin() {}

    public static boolean active() { return Selves.everyone().stream().anyMatch(s -> s.count() > 1); }

    public static String status() {
        int people = 0, bodies = 0, houses = 0;
        for (Selves s : Selves.everyone()) { if (s.count() > 1) { people++; bodies += s.count() - 1; } if (FullHouse.HOUSE.surging(s.p)) houses++; }
        return bodies == 0 && houses == 0 ? "Nobody is in more than one place." : people + " player(s) with " + bodies + " more of themselves out" + (houses > 0 ? ", " + houses + " Full House(s)" : "")
                + ". The most bodies out at once is the server setting duplicationMostBodies (" + com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.duplicationMostBodies.get() + ").";
    }

    public static String start(ServerPlayer target, int variant) {
        if (target == null) return "Select an online player.";
        String name = target.getName().getString();
        if (!NewPowers.wields(target, NewPowers.DUPLICATION)) return name + " hasn't got Duplication: give it to them first.";
        if (variant == 1) {
            FullHouse.HOUSE.pool(target).spentUntil = -1000;
            FullHouse.HOUSE.glow(target, 1);
            FullHouse.HOUSE.sync(target, true);
            return name + "'s Full House is ready: they press Step Out and All Together at once.";
        }
        Selves s = Selves.of(target);
        int n = 0;
        while (s.wont() == null && n < 8 && s.stepOut(DupGeometry.beside(target.position(), com.jayptucker.heroesevolved.combat.StyleHits.level(target), s.count() - 1), One.Job.FOLLOW, false) != null) n++;
        return n == 0 ? "No more of " + name + " can step out: " + (s.folded() <= 0 ? "they are all out." : "they have too few hearts to share, or no room.") : n + " more of " + name + " out, with their hearts shared between them.";
    }

    /** Everybody home, with all their hearts, and nobody Beside Themselves. */
    public static String reset(MinecraftServer server) {
        int bodies = Selves.everyone().stream().mapToInt(s -> s.count() - 1).sum();
        for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) { com.jayptucker.heroesevolved.newpower.Casts.forget(p, NewPowers.DUPLICATION); DuplicationService.forget(p); }
        DuplicationService.clear();
        return bodies + " body(ies) folded home. Anyone left at home for good stays there.";
    }
}

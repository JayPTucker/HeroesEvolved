package com.jayptucker.heroesevolved.shade;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** What the admin console shows of Shade and can do to it: whatever it has left standing in the world, taken back. */
public final class ShadeAdmin {
    private ShadeAdmin() {}

    private static int lights(MinecraftServer server) { int n = 0; for (ServerLevel level : server.getAllLevels()) n += Lights.all(level).size(); return n; }
    private static int dusks(MinecraftServer server) { int n = 0; for (ServerLevel level : server.getAllLevels()) n += Dusk.all(level).size(); return n; }
    private static int under(MinecraftServer server) { int n = 0; for (ServerPlayer p : server.getPlayerList().getPlayers()) if (Under.is(p)) n++; return n; }

    public static boolean active(MinecraftServer server) { return lights(server) + dusks(server) + under(server) > 0; }

    public static String status(MinecraftServer server, @Nullable ServerPlayer target) {
        String own = target == null || !ShadeService.wields(target) ? "" : target.getName().getString() + ": " + Umbra.UMBRA.home(target) + " of " + (int) Umbra.UMBRA.capacity(target)
                + " shadows home" + (Umbra.UMBRA.spent(target) ? ", Shadowless" : Turnabout.on(target) ? ", in Turnabout" : "") + (Under.is(target) ? ", under the ground" : "") + ". ";
        return own + lights(server) + " light(s) covered or set down, " + dusks(server) + " made dark(s), " + under(server) + " player(s) under the ground."
                + " Covered lights are never broken: each opens again by itself after 30 seconds.";
    }

    /** 0: every shadow home and Turnabout ready; 1: their shadow gets up and goes; 2: up out of the ground. */
    public static String act(@Nullable ServerPlayer target, int variant) {
        if (target == null) return "Select an online player.";
        String name = target.getName().getString();
        if (variant == 2) {
            if (!Under.is(target)) return name + " isn't under the ground.";
            Under.up(target, null);
            return name + " is up on their feet.";
        }
        if (!ShadeService.wields(target)) return name + " doesn't have Shade.";
        if (variant == 0) {
            Umbra.UMBRA.caught(target); Umbra.UMBRA.allHome(target); Umbra.UMBRA.glow(target, 1); Umbra.UMBRA.fill(target);
            return name + "'s shadows are all home, and Turnabout is ready (sneak and use Movement).";
        }
        if (Umbra.UMBRA.surging(target) || Umbra.UMBRA.surge(target, true)) { Umbra.UMBRA.endSurge(target); return name + "'s shadow has got up and gone. It comes back by itself."; }
        return name + " is Shadowless already.";
    }

    /** Opens every hand, lifts every dusk and stands everyone up. */
    public static String cancel(MinecraftServer server) {
        int n = lights(server), d = dusks(server), u = 0;
        for (ServerLevel level : server.getAllLevels()) {
            for (Lights.Held held : List.copyOf(Lights.all(level))) Lights.open(level, held.pos());
            for (Dusk.Patch patch : List.copyOf(Dusk.all(level))) Dusk.lift(level, patch);
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (Under.is(p)) { Under.up(p, null); u++; }
        return "Lit " + n + " light(s) again, lifted " + d + " made dark(s) and stood " + u + " player(s) up.";
    }
}

package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.gifted.MobTide;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** The console's Hydrokinesis row: whose water is out where, and what an admin can hand somebody to try it with. */
public final class HydroAdmin {
    public static final String[] STARTS = {"Selected: their water lies 10 blocks ahead", "Selected: High Tide ready", "Selected's water back, full size"};

    private HydroAdmin() {}

    private static long out(MinecraftServer server) {
        return server.getPlayerList().getPlayers().stream().filter(HydroMoves::mine).mapToLong(p -> Waters.of(p).stream().filter(b -> b.away() && b.shape != Waters.Shape.GONE).count()).sum();
    }
    public static boolean active(MinecraftServer server) { return out(server) > 0 || MobTide.count() > 0; }

    public static String status(MinecraftServer server) {
        long out = out(server), low = server.getPlayerList().getPlayers().stream().filter(HydroMoves::mine).filter(Waters::gone).count();
        return (out + MobTide.count() == 0 ? "Everybody's water is at home." : out + " of players' out of their hands, and " + MobTide.count() + " of gifted mobs'.")
                + (low > 0 ? " " + low + " with none at all." : "");
    }

    public static String start(ServerPlayer target, int variant) {
        if (target == null) return "Select an online player.";
        String name = target.getName().getString();
        if (!NewPowers.wields(target, ModAbilities.HYDROKINESIS_ID)) return name + " hasn't got Hydrokinesis: give it to them first.";
        switch (variant) {
            case 0 -> {
                Waters.Body b = Waters.take(target);
                if (b == null) return name + "'s water is busy, frozen or gone.";
                Vec3 want = target.position().add(HydroMoves.level(target).scale(10)), floor = HydroGeometry.ground(target.serverLevel(), want.add(0, 1, 0), 3, 8);
                if (floor == null) return "There's no ground 10 blocks ahead of " + name + ".";
                Waters.stopWork(b);
                Waters.set(b, Waters.Shape.LYING, floor, floor, 0, List.of());
                return name + "'s water lies 10 blocks ahead. Call the Tide brings it back through whoever is between.";
            }
            case 1 -> { Tides.TIDES.topUp(target); Tides.TIDES.glow(target, 1); Tides.TIDES.sync(target, true);
                return name + "'s High Tide is ready: they press Water Whip and Call the Tide at once."; }
            default -> { return Tides.TIDES.topUp(target) ? name + " has their water back." : name + " already had all of it."; }
        }
    }

    /** Everybody's water home, and the gifted mobs' into the ground. */
    public static String reset(MinecraftServer server) {
        int n = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (HydroMoves.mine(p)) for (Waters.Body b : List.copyOf(Waters.of(p))) if (b.away() && b.shape != Waters.Shape.GONE) {
            Waters.stopWork(b); Waters.home(b); n++;
        }
        return "Called " + (n + MobTide.dropAll()) + " home. Nobody was hit.";
    }
}

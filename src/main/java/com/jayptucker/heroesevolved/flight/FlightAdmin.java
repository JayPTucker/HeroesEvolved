package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.server.level.ServerPlayer;

/** The admin console's Flight row: somebody's height, a great twister, and Terminal. */
public final class FlightAdmin {
    public static final String[] STARTS = {"Selected: as fast as they get", "Selected: a great twister in front of them", "Selected: Terminal now"};
    private FlightAdmin() {}
    private static long up() { return Height.HEIGHT.pools().stream().filter(pool -> pool.player.isAlive() && FlightService.hasActiveSession(pool.player)).count(); }
    public static boolean active() { return up() > 0 || !Casts.all(Tempests.Twister.class).isEmpty(); }
    public static String status() {
        long n = up(), t = Casts.all(Tempests.Twister.class).size();
        return (n == 0 ? "Nobody is flying" : n + (n == 1 ? " person is flying" : " people are flying")) + (t == 0 ? "." : ", and " + t + (t == 1 ? " twister is" : " twisters are") + " still turning.");
    }
    public static String start(ServerPlayer target, int variant) {
        if (target == null) return "Select an online player.";
        String name = target.getName().getString();
        if (!NewPowers.wields(target, ModAbilities.FLIGHT_ID)) return name + " hasn't got Flight: give it to them first.";
        switch (variant) {
            case 0 -> {
                if (!FlightService.hasActiveSession(target)) FlightService.startFlightSession(target, 0);
                Height.give(target, Height.HEIGHT.capacity(target));
                return name + " is as fast as if they'd fallen " + Math.round(Height.fallen(target)) + " blocks. It goes when they land.";
            }
            case 1 -> { Tempests.stand(target, FlightMoves.ground(target, target.position().add(FlightMoves.forward(target).scale(8)), 24), 1); return "A great twister is standing in front of " + name + "."; }
            default -> { return Height.HEIGHT.surge(target, true) ? name + " can't slow down for 8 seconds. Then they'll black out." : name + " already has it, or is still out cold."; }
        }
    }
    public static String reset() {
        int n = 0;
        for (Tempests.Twister t : Casts.all(Tempests.Twister.class)) { t.stop(); n++; }
        for (var pool : Height.HEIGHT.pools()) { Height.HEIGHT.endSurge(pool.player); if (Height.HEIGHT.spent(pool.player)) Height.wake(pool.player); }
        return "Let " + n + (n == 1 ? " twister" : " twisters") + " go, and woke anyone who was out.";
    }
}

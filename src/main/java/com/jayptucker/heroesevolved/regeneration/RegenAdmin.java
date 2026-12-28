package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** The admin console's Regeneration row: who has grown what, one of everything, Every Scar, and all of it shed. */
public final class RegenAdmin {
    public static final String[] STARTS = {"Selected: something different on every part", "Selected: Every Scar, for 8 seconds", "Selected: put down, as if they'd been killed"};
    private RegenAdmin() {}
    private static long growing(MinecraftServer server) { return server.getPlayerList().getPlayers().stream().filter(p -> !Growths.GROWTHS.parts(p).isEmpty()).count(); }
    public static boolean active(MinecraftServer server) { return growing(server) > 0; }
    public static String status(MinecraftServer server) {
        int n = server.getPlayerList().getPlayers().stream().mapToInt(p -> Growths.GROWTHS.parts(p).size()).sum(); long who = growing(server);
        return n == 0 ? "Nobody has anything grown." : n + (n == 1 ? " part has grown something, on " : " parts have grown something, on ") + who + (who == 1 ? " player." : " players.");
    }
    public static String start(ServerPlayer target, int variant) {
        if (target == null) return "Select an online player.";
        String name = target.getName().getString();
        if (!NewPowers.wields(target, ModAbilities.REGENERATION_ID)) return name + " hasn't got Regeneration: give it to them first.";
        return switch (variant) {
            case 0 -> {
                Growths.GROWTHS.shed(target);
                Growth[] kinds = Growth.values();
                int i = 0;
                for (Growth.Part part : Growth.Part.ALL) Growths.GROWTHS.grow(target, part, kinds[i++ % kinds.length]);
                yield name + " has something different on every part. It sheds as usual.";
            }
            case 1 -> Growths.GROWTHS.surge(target, true) ? name + ": Every Scar, for 8 seconds. Then they're all pink." : name + " already has it, or is still pink.";
            default -> { BodyService.lay(target, 100); yield name + " is down for 5 seconds."; }
        };
    }
    public static String reset(MinecraftServer server) {
        int n = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) n += Growths.GROWTHS.shed(p);
        return "Shed " + n + (n == 1 ? " growth." : " growths.");
    }
}

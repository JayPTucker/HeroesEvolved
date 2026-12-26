package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.gifted.MobEmber;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** The console's Pyrokinesis row: who has gone dark, and what an admin can hand somebody to try it with. */
public final class PyroAdmin {
    public static final String[] STARTS = {"Every foe within 12 blocks goes dark", "Selected: Runaway ready", "Selected's breath back"};

    private PyroAdmin() {}

    public static boolean active() { return Embers.total() > 0 || MobEmber.count() > 0; }

    public static String status(MinecraftServer server) {
        int puffed = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (Breaths.BREATHS.spent(p)) puffed++;
        return (active() ? Embers.total() + " gone dark for players, and " + MobEmber.count() + " for gifted mobs." : "Nobody has gone dark.")
                + (puffed > 0 ? " " + puffed + " out of puff." : "");
    }

    public static String start(ServerPlayer target, int variant) {
        if (target == null) return "Select an online player.";
        String name = target.getName().getString();
        if (!NewPowers.wields(target, ModAbilities.PYROKINESIS_ID)) return name + " hasn't got Pyrokinesis: give it to them first.";
        switch (variant) {
            case 0 -> {
                int n = 0;
                for (LivingEntity foe : StyleHits.foes(target, target.position(), 12)) { foe.setRemainingFireTicks(160); if (Embers.starve(target, foe)) n++; }
                return n == 0 ? "No foe of " + name + "'s within 12 blocks that fire can hold." : n + " foe(s) dark. Any fire of " + name + "'s opens them.";
            }
            case 1 -> { Breaths.BREATHS.breathe(target); Breaths.BREATHS.glow(target, 1); Breaths.BREATHS.sync(target, true);
                return name + "'s Runaway is ready: they press Cinder Spear and Dragon's Breath at once."; }
            default -> { return Breaths.BREATHS.breathe(target) ? name + " has their breath back." : name + " wasn't out of puff."; }
        }
    }

    /** Every dark body out, the players' and the gifted mobs', with nobody burst. */
    public static String reset() {
        int n = Embers.total();
        Embers.clear();
        return "Put out " + (n + MobEmber.dropAll()) + " waiting fire(s). Nothing burst.";
    }
}

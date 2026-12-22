package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.AgedBlocksPayload;
import com.jayptucker.heroesevolved.network.AgedBlocksPayload.Kind;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** Entropy in the admin console: what is old in the world just now, two things to test it with, and putting it all back. */
public final class EntropyAdmin {
    private EntropyAdmin() {}

    public static boolean active() { return !Places.all().isEmpty() || !Surfaces.patches().isEmpty(); }

    public static String status() {
        int gone = 0;
        for (Places.Body b : Places.all()) for (int s : b.state) if (s == Places.GONE) gone++;
        return Places.all().size() + " body(ies) with an edge on them (" + gone + " place(s) broken), " + Surfaces.patches().size() + " stretch(es) of old ground or wall."
                + " Broken gear and fallen walls come back by themselves: a player's within 10 seconds, a wall's within 20.";
    }

    public static String start(ServerPlayer target, int variant) {
        if (target == null) return "Select an online player.";
        if (!NewPowers.wields(target, NewPowers.ENTROPY)) return target.getName().getString() + " hasn't got Entropy: give it to them first.";
        if (variant == 0) { Grey.GREY.fill(target); return target.getName().getString() + "'s arms are grey to the shoulder: every streak is back."; }
        int n = 0;
        for (LivingEntity t : StyleHits.foes(target, target.position(), 10)) if (Places.ages(target, t)) { Places.wither(target, t); n++; }
        return n == 0 ? "No foe within 10 blocks of " + target.getName().getString() + " can go old." : n + " foe(s) within 10 blocks of " + target.getName().getString() + " are old in all four places. One knock breaks one.";
    }

    /** Everybody and everything as it was, at once, on every screen. */
    public static String reset(MinecraftServer server) {
        int bodies = Places.all().size(), ground = Surfaces.patches().size();
        for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) EntropyService.forget(p);
        for (Places.Body b : Places.all()) Places.lift(b.body);
        EntropyService.clear();
        if (!server.getPlayerList().getPlayers().isEmpty()) PacketDistributor.sendToAllPlayers(new AgedBlocksPayload(AgedBlocksPayload.EVERY, Kind.CLEAR, Vec3.ZERO, 0, List.of()));
        return "Nothing is old any more: " + bodies + " body(ies) and " + ground + " stretch(es) of ground put back. A wall that has already fallen comes back within 20 seconds.";
    }
}

package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Two friends who can do something for a machine. <b>Wind-Up:</b> a friend of Superspeed takes hold of a wheel and runs round and round
 * with it, and for six seconds everything they've built goes three times as fast. <b>Nobody Touched It:</b> a friend of Invisibility puts
 * a hand on one, and it isn't there. It can't be broken till it's gone off.
 */
public final class AssemblyPartners {
    public static final int WOUND = 120, AGAIN = 400, RUNS = 12;
    public static final double HOLDS = 3, RUNNING = .3, FAST = 3;
    private static final Map<UUID, Long> UNTIL = new HashMap<>(), NEXT = new HashMap<>();
    private static final Map<ServerPlayer, Vec3> WAS = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> ROUND = new WeakHashMap<>();
    private AssemblyPartners() {}

    /** How many times as fast everything of theirs goes. */
    static double fast(ServerPlayer p) { return UNTIL.getOrDefault(p.getUUID(), -1000L) > p.serverLevel().getGameTime() ? FAST : 1; }

    static void tick() {
        for (Work w : Works.all()) {
            if (w.gone || !w.has(BitKind.WHEEL) || NEXT.getOrDefault(w.owner.getUUID(), -1000L) > w.now()) continue;
            for (ServerPlayer f : w.level.players()) {
                if (f == w.owner || f.distanceToSqr(w.at) > HOLDS * HOLDS || !NewPowers.wields(f, ModAbilities.SUPERSPEED_ID) || !Allies.allied(w.owner, f)) continue;
                Vec3 was = WAS.put(f, f.position());
                if (was == null || was.distanceTo(f.position()) < RUNNING) continue;
                if (ROUND.merge(f, 1, Integer::sum) < RUNS) continue;
                ROUND.remove(f);
                windUp(w.owner, f, w);
                return;
            }
        }
        if (WAS.size() > 32) WAS.clear();
    }
    static void windUp(ServerPlayer p, ServerPlayer friend, Work w) {
        long now = p.serverLevel().getGameTime();
        UNTIL.put(p.getUUID(), now + WOUND); NEXT.put(p.getUUID(), now + AGAIN);
        for (Work o : Works.of(p)) { o.readyAt = Math.min(o.readyAt, now + 2); o.tell = true; AssemblyMoves.show(p, Piece.MATTER_WOUND, o.middle(), o.middle().add(0, 1, 0), WOUND / 20.0, null); }
        if (friend != null) { AssemblyMoves.say(friend, "assembly.heroesevolved.wound_up_you", p.getDisplayName()); AssemblyMoves.say(p, "assembly.heroesevolved.wound_up", friend.getDisplayName()); }
        AssemblyMoves.sound(p, w.at, SoundEvents.COPPER_PLACE, 1.2F, 1.8F);
        AssemblyMoves.sound(p, w.at, SoundEvents.BEACON_POWER_SELECT, .8F, 1.9F);
    }
    /** A hand on it. False if it isn't that sort of friend. */
    static boolean hides(ServerPlayer friend, Work w) {
        if (w.unseen || !NewPowers.wields(friend, ModAbilities.INVISIBILITY_ID)) return false;
        w.unseen = true; w.tell = true;
        ArmPosePayload.show(friend, ArmPose.MATTER_PUT, 12);
        AssemblyMoves.say(w.owner, "assembly.heroesevolved.not_there", friend.getDisplayName());
        AssemblyMoves.say(friend, "assembly.heroesevolved.not_there_you");
        AssemblyMoves.sound(w.owner, w.at, SoundEvents.AMETHYST_BLOCK_CHIME, .7F, .7F);
        return true;
    }
    static void forget(ServerPlayer p) { UNTIL.remove(p.getUUID()); NEXT.remove(p.getUUID()); }
    static void clear() { UNTIL.clear(); NEXT.clear(); WAS.clear(); ROUND.clear(); }
}

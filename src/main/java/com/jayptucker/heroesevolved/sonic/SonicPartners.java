package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.flight.Wings;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.sonic.Note.Kind;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Two friends who can do something with a note. <b>Singing Stones:</b> stones a friend of Geokinesis has stood up go on singing whatever's
 * sung beside them. <b>Fly-past:</b> a friend of Flight picks a note up as they go through it, and carries it off.
 */
public final class SonicPartners {
    private static final int SINGS = 200, AGAIN = 400;
    private static final Map<UUID, Long> STONES = new HashMap<>();
    private SonicPartners() {}

    /** Asked once a tick for each singer with something sounding. */
    static void rings(ServerPlayer p, List<Note> mine) {
        long now = Notes.now(p);
        for (LivingEntity f : now % 2 == 0 ? Casts.friends(p, p.position(), 64, false) : List.<LivingEntity>of()) {
            if (!(f instanceof ServerPlayer friend) || !NewPowers.wields(friend, ModAbilities.FLIGHT_ID) || !Wings.flying(friend)) continue;
            for (Note n : mine) if (n.kind == Kind.SUNG && n.on == null && n.sounding() && n.at.distanceToSqr(middle(friend)) < 9) {
                n.on = friend; n.kind = Kind.CARRIED;
                Notes.tell(n);
                SonicMoves.say(friend, "sonic.heroesevolved.fly_past", p.getDisplayName());
                SonicMoves.sound(p, n.at, SoundEvents.NOTE_BLOCK_CHIME.value(), 1, 1.6F);
                break;
            }
        }
    }
    private static Vec3 middle(LivingEntity t) { return t.getBoundingBox().getCenter(); }
    /** The rings bunch up in front of somebody quick. */
    static double faster(Note n) {
        if (n.kind != Kind.CARRIED || n.on == n.owner || !(n.on instanceof ServerPlayer friend)) return 1;
        return 1 + Math.min(1.5, com.jayptucker.heroesevolved.flight.FlightVisualGeometry.travel(friend).length());
    }

    /** A note sung inside a circle of stones: every one of them goes on singing it. {@code stones}: where they stand. */
    static boolean stones(ServerPlayer p, Vec3 at) {
        long now = Notes.now(p);
        if (now - STONES.getOrDefault(p.getUUID(), -10_000L) < AGAIN) return false;
        for (LivingEntity f : Casts.friends(p, at, 24, false)) {
            if (!(f instanceof ServerPlayer friend) || !NewPowers.wields(friend, ModAbilities.PHASING_ID)) continue;
            List<Vec3> up = new ArrayList<>();
            for (BlockPos q : com.jayptucker.heroesevolved.phasing.Earthworks.tops(friend)) {
                Vec3 top = Vec3.atBottomCenterOf(q.above());
                if (top.subtract(at).horizontalDistance() < 12 && up.stream().noneMatch(o -> o.distanceToSqr(top) < 4)) up.add(top);
            }
            if (up.size() < 3) continue;
            STONES.put(p.getUUID(), now);
            for (int i = 0; i < Math.min(5, up.size()); i++) {
                Note n = new Note(p, Kind.ECHO, up.get(i).add(0, .6, 0), SINGS);
                n.phase = -i * 4;
                Notes.put(n);
                StyleHits.sound(p, n.at, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, .6F + .1F * i);
            }
            SonicMoves.say(p, "sonic.heroesevolved.stones");
            SonicMoves.say(friend, "sonic.heroesevolved.stones");
            return true;
        }
        return false;
    }
    static void forget(ServerPlayer p) { STONES.remove(p.getUUID()); }
    static void clear() { STONES.clear(); }
}

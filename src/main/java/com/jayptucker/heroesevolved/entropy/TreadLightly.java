package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry;
import com.jayptucker.heroesevolved.heavyweight.Load;
import com.jayptucker.heroesevolved.network.AgedBlocksPayload.Kind;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Together;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.entropy.EntropyGeometry.*;
import static com.jayptucker.heroesevolved.entropy.EntropyService.*;

/**
 * Tread Lightly (with a Heavyweight, {@code heavyweight/Burden}): with four weights or more on them every footfall is a hard
 * knock to whatever an Entropy friend has made old, a block out for each weight. What will go at the next step sheds its
 * dust at this one. It only ever takes what Entropy could have broken: the same blocks, asked the same way.
 *
 * <p>As enemies: a hand on what a Heavyweight holds runs down into their arms, and the next blow bursts it over them.
 */
public final class TreadLightly {
    /** Blocks one step brings down at most, ticks for rot to get from a load into the arms, and how long it stays there. */
    private static final int MOST = 48, INTO_ARMS = 40, STAYS = 200;
    private record Rotten(ServerPlayer by, ServerPlayer holder, Load.Held load, long since) {}
    private static final Map<UUID, Rotten> ROTTEN = new HashMap<>();

    private TreadLightly() {}

    /** {@code h} has put a foot down with {@code weight} on them. */
    public static void step(ServerPlayer h, int weight) {
        if (weight < HeavyweightGeometry.ROOTED) return;
        Vec3 at = h.position();
        double reach = Math.min(9, weight) + .5;
        for (ServerPlayer e : h.serverLevel().players()) {
            if (e != h && (!NewPowers.wields(e, NewPowers.ENTROPY) || !Allies.allied(h, e)) || e == h && !NewPowers.wields(h, NewPowers.ENTROPY)) continue;
            // Only what stands: the ground they walk on carries them.
            List<BlockPos> near = Surfaces.oldNear(e, at, reach + 3).stream().filter(c -> c.getY() >= Math.floor(at.y + .1)).toList();
            List<BlockPos> goes = Ruin.nearest(near.stream().filter(c -> flat(c, at) <= reach).toList(), at, MOST);
            int n = 0;
            if (!goes.isEmpty()) n = Surfaces.crumble(e, at, goes, 6, WALL_BACK, Kind.FALL);
            for (Places.Body b : Places.by(e)) if (b.body.onGround() && b.body.level() == h.level() && b.body.position().subtract(at).horizontalDistance() < reach && Math.abs(b.body.getY() - at.y) < 3) n += Places.breaks(h, b.body, 15, 1);
            // And what the next step will take lets go of its dust now.
            int dust = 0;
            for (BlockPos c : Ruin.nearest(near.stream().filter(c -> flat(c, at) > reach).toList(), at, 60)) if ((c.getX() * 7 + c.getY() * 3 + c.getZ() * 5 & 3) == 0 && dust++ < 8)
                show(e, Piece.TG_SIFT, Vec3.atCenterOf(c), at, 1, null, c.getY());
            if (n == 0) continue;
            show(e, Piece.TG_TREAD, at, goes.isEmpty() ? at.add(StyleHits.level(h)) : Vec3.atCenterOf(goes.getFirst()), reach, null, Math.min(15, weight));
            sound(e, at, SoundEvents.DECORATED_POT_SHATTER, 1, .5F);
            if (e == h) continue;
            Together.found(h, NewPowers.HEAVYWEIGHT, "tread_lightly");
            Together.found(e, NewPowers.ENTROPY, "tread_lightly");
        }
    }
    private static double flat(BlockPos c, Vec3 at) { return Math.hypot(c.getX() + .5 - at.x, c.getZ() + .5 - at.z); }

    // ---- As enemies

    /** Handprint on what a foe holds up. False when that isn't what is looked at. */
    static boolean press(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), end = StyleHits.reach(p, eye, p.getLookAngle(), REACH + 1);
        for (ServerPlayer h : p.serverLevel().players()) {
            Load.Held load = h == p ? null : Load.tool(h);
            if (load == null || load.body != null || !Casts.foe(p, h)) continue;
            double r = Math.max(.6, load.heft.half() + .1);
            Vec3 mid = load.middle();
            AABB box = new AABB(mid, mid).inflate(r);
            double far = box.contains(eye) ? 0 : box.clip(eye, end).map(at -> at.distanceToSqr(eye)).orElse(-1.0);
            // A hand on whoever is under it is a hand on them.
            if (far < 0 || h.getBoundingBox().clip(eye, end).map(at -> at.distanceToSqr(eye) < far).orElse(false)) continue;
            pose(p, ArmPose.ENT_PRINT, 12);
            later(p, PRINT_LANDS, () -> {
                if (load.heft.getVehicle() != h || !pay(p, 1)) return;
                ROTTEN.put(h.getUUID(), new Rotten(p, h, load, h.serverLevel().getGameTime()));
                show(p, Piece.ENT_PRINT, load.middle(), eye, 1.2, null);
                sound(p, load.middle(), SoundEvents.COPPER_BULB_TURN_OFF, .8F, .6F);
                say(p, "entropy.heroesevolved.tread_print"); say(h, "heavyweight.heroesevolved.rotting");
            });
            return true;
        }
        return false;
    }
    /** {@code h} has been hit: what they hold goes, if it has gone far enough. */
    public static void struck(ServerPlayer h) {
        Rotten r = ROTTEN.isEmpty() ? null : ROTTEN.get(h.getUUID());
        if (r == null || r.holder != h || h.serverLevel().getGameTime() - r.since < INTO_ARMS) return;
        ROTTEN.remove(h.getUUID());
        if (r.load.heft.getVehicle() != h) return;
        Vec3 at = r.load.middle();
        show(r.by, Piece.TG_BURST, at, h.position(), Math.max(.8, r.load.heft.half() * 1.6), null, r.load.weight());
        sound(r.by, at, SoundEvents.DECORATED_POT_SHATTER, 1.2F, .5F);
        sound(r.by, at, SoundEvents.GRAVEL_BREAK, 1.4F, .6F);
        int weight = r.load.weight();
        Load.drop(r.load);
        Casts.hurt(r.by, h, damage(r.by, 3 + 1.5 * weight));
    }
    static void tick() {
        for (Rotten r : List.copyOf(ROTTEN.values())) {
            long had = r.holder.level().getGameTime() - r.since;
            // Thrown or set down first: it was only ever on that.
            if (r.holder.isRemoved() || r.by.isRemoved() || had > STAYS || r.load.heft.getVehicle() != r.holder) { ROTTEN.remove(r.holder.getUUID(), r); continue; }
            if (had == INTO_ARMS) { Places.ripen(r.by, r.holder, Place.HOLDS); sound(r.by, r.holder.position(), SoundEvents.COPPER_BULB_TURN_OFF, 1, .5F); }
            if (had % 12 == 6) show(r.by, Piece.TG_SIFT, r.load.middle(), r.holder.position(), 1, null, (int) had);
        }
    }
    static void forget(ServerPlayer p) { ROTTEN.remove(p.getUUID()); }
    static void clear() { ROTTEN.clear(); }
}

package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.shade.Under;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Together;
import com.jayptucker.heroesevolved.shade.Marks;
import com.jayptucker.heroesevolved.shade.Shadows;
import com.jayptucker.heroesevolved.shade.Underhand;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.entropy.EntropyGeometry.*;
import static com.jayptucker.heroesevolved.entropy.EntropyService.*;

/**
 * Moth-Eaten (with a Shade): an edge laid on a friend's shadow runs along it, does it no harm, and goes on into whatever
 * shadow that one lies against, and the next. A foe's shadow goes to holes first, and about a second later so do they, in the
 * same places. Whoever's shadow lies apart, in noon light or behind a lamp set down between, is never reached: the edge asks
 * the same question Shade's own blows do ({@code shade/Underhand.touch}).
 *
 * <p>As enemies: a shadow with holes in it hides nobody. {@code shade/GoUnder} asks {@link #holed}.
 */
public final class MothEaten extends Casts.Cast {
    /** Blocks of shadow it runs along in a tick (four times its pace on a body), ticks from a shadow to its body, from each piece of them to the next, and the longest it goes on. */
    private static final double RUNS = .4;
    private static final int BODY = 20, PIECE = 14, LASTS = 260, MOST = 12;
    /** Ticks a foe's own shadow stays full of holes. */
    public static final int HOLED = 100;
    private static final Place[] UP = {Place.LEGS, Place.CHEST, Place.HEAD, Place.HOLDS};
    private static final Map<UUID, Long> FOES = new HashMap<>();

    /** {@code at}: the tick its shadow was reached; {@code through}: the tick the edge is out of the far end of it. */
    private record Eaten(int at, int through, boolean foe) {}
    private final Map<LivingEntity, Eaten> eaten = new LinkedHashMap<>();
    private final ServerPlayer shade;

    private MothEaten(ServerPlayer p, ServerPlayer shade) { super(p, NewPowers.ENTROPY); this.shade = shade; reach(shade); }

    /** Handprint on the ground, in the shadow of somebody who has a hand in it. False when there is none there. */
    static boolean press(ServerPlayer p) {
        var hit = Handprint.wall(p);
        if (hit == null) return false;
        Vec3 at = hit.getLocation();
        ServerPlayer friend = null, foe = null;
        for (ServerPlayer s : p.serverLevel().players()) {
            if (s == p || !NewPowers.wields(s, NewPowers.SHADE) || s.distanceToSqr(p) > 32 * 32) continue;
            Shadows.Fall fall = Shadows.fall(s);
            if (!fall.lies() || fall.off(at) > .75) continue;
            if (Allies.allied(p, s)) friend = s; else if (Casts.foe(p, s)) foe = s;
        }
        if (friend == null && foe == null) return false;
        ServerPlayer mine = friend, theirs = foe;
        pose(p, ArmPose.ENT_PRINT, 12);
        later(p, PRINT_LANDS, () -> {
            if (!pay(p, 1)) return;
            show(p, Piece.ENT_PRINT, at, at.add(0, 1, 0), 1, null);
            sound(p, at, SoundEvents.COPPER_BULB_TURN_OFF, .8F, .6F);
            if (mine != null) { Casts.stop(p, MothEaten.class); Casts.start(new MothEaten(p, mine)); return; }
            FOES.put(theirs.getUUID(), theirs.serverLevel().getGameTime() + HOLED);
            Marks.HOLED.on(theirs, 1, HOLED);
            say(theirs, "shade.heroesevolved.holed");
        });
        return true;
    }
    /** Whether a foe's hand has left {@code s}'s shadow too full of holes to go into. */
    public static boolean holed(ServerPlayer s) { Long until = FOES.isEmpty() ? null : FOES.get(s.getUUID()); return until != null && s.serverLevel().getGameTime() < until; }

    private void reach(LivingEntity t) {
        Shadows.Fall fall = Shadows.fall(t);
        int runs = (int) Math.ceil(Math.max(1.5, fall.foot().distanceTo(fall.tip())) / RUNS);
        eaten.put(t, new Eaten(age, age + runs, t != shade && Places.ages(p, t)));
    }

    @Override protected boolean loose() { return true; }

    @Override protected boolean tick() {
        // Gone under, they have no shadow up here for it to run along.
        if (!shade.isAlive() || shade.level() != level || eaten.size() == 1 && Under.is(shade)) return false;
        boolean busy = false;
        for (Map.Entry<LivingEntity, Eaten> e : List.copyOf(eaten.entrySet())) {
            LivingEntity t = e.getKey();
            Eaten at = e.getValue();
            if (!t.isAlive() || t.level() != level) continue;
            int had = age - at.at;
            // How far along its shadow the holes are, on a foe; a friend's only shows the edge going by.
            if (had % 4 == 1 && (at.foe ? had < BODY + 4 * PIECE + 40 : age <= at.through + 6)) Marks.HOLED.on(t, at.foe ? Math.min(1, had / (double) Math.max(1, at.through - at.at)) : -Math.min(1, had / (double) Math.max(1, at.through - at.at)), 12);
            if (at.foe) for (int i = 0; i < UP.length; i++) if (had == BODY + i * PIECE && Places.ripen(p, t, UP[i])) sound(p, t.position(), SoundEvents.COPPER_BULB_TURN_OFF, .5F, .6F + .1F * i);
            busy |= at.foe ? had <= BODY + 4 * PIECE : age <= at.through;
            if (age < at.through || age > at.through + 40 || (age - at.through) % 5 != 0) continue;
            busy = true;
            if (eaten.size() >= MOST) continue;
            Shadows.Fall fall = Shadows.fall(t);
            // Pulled in, or no light left to throw it by, it goes no further. In the dark it is all one shadow, and it does.
            for (LivingEntity next : StyleHits.foes(p, t.position(), 12)) {
                if (eaten.containsKey(next) || !Underhand.touch(level, fall, Shadows.fall(next)) || eaten.size() >= MOST) continue;
                reach(next);
                sound(p, next.position(), SoundEvents.MOSS_CARPET_STEP, .7F, .5F);
                if (eaten.size() == 2) { Together.found(p, NewPowers.ENTROPY, "moth_eaten"); Together.found(shade, NewPowers.SHADE, "moth_eaten"); }
            }
        }
        return busy && age < LASTS;
    }

    static void forget(ServerPlayer p) { FOES.remove(p.getUUID()); }
    static void clear() { FOES.clear(); }
}

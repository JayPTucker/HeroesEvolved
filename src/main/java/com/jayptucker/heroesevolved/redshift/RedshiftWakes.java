package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.intro.Assailant;
import com.jayptucker.heroesevolved.intro.AwakeningScene;
import com.jayptucker.heroesevolved.intro.Danger;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.redshift.RedshiftService.*;

/**
 * How Redshift wakes: a blow they can't get away from. They flinch; and they are forty blocks off, looking back at
 * themselves still standing there as the blow goes through. Then their light catches up with them, by way of whoever swung.
 */
public final class RedshiftWakes implements AwakeningScene {
    /** After the release: when the blow goes through what they left there, when that sets off after them, and how long it takes. */
    static final int THROUGH = 7, SETS_OFF = 34, COMES = 11;
    public static final int RELEASES = 62;
    private static final double FAR = 40, PACE = 3.4;

    private static final class Scene {
        Assailant foe;
        Paths.Path path;
        int stops;
        boolean struck;
    }
    private final Map<UUID, Scene> scenes = new HashMap<>();

    @Override public void begin(Who who) {
        Scene s = new Scene();
        s.foe = Assailant.of(who, 14);
        scenes.put(who.owner().getUUID(), s);
    }
    @Override public void charge(Who who, int age) {
        Scene s = scenes.get(who.owner().getUUID());
        if (s != null) s.foe.comes(who.owner(), who.frame(), 1.8, age, RedshiftMotion.AWAKENED + THROUGH);
    }

    /** The longest way out there is, straight back from what is coming first, then further and further round. */
    private static Paths.Path away(ServerPlayer p, Vec3 back) {
        Paths.Path best = null;
        for (int i = 0; i < 9; i++) {
            Paths.Path path = Paths.walk(p, List.of(p.position().add(back.yRot((i % 2 * 2 - 1) * ((i + 1) / 2) * .42F).scale(FAR))), false, .7);
            if (best == null || path.length() > best.length() + 3) best = path;
            if (best.length() > 32) break;
        }
        return best.length() < 1 ? Paths.walk(p, List.of(p.position().add(0, .01, 0)), true, .7) : best;
    }
    private Scene ready(Who who) {
        Scene s = scenes.computeIfAbsent(who.owner().getUUID(), id -> { Scene made = new Scene(); made.foe = Assailant.of(who, 14); return made; });
        if (s.path == null) {
            Vec3 from = s.foe.from(), back = from == null ? who.facing().scale(-1) : who.owner().position().subtract(from).multiply(1, 0, 1);
            s.path = away(who.owner(), back.lengthSqr() < 1e-4 ? who.facing().scale(-1) : back.normalize());
            s.stops = Math.max(2, (int) Math.ceil(s.path.length() / PACE)) + 1;
        }
        return s;
    }

    @Override public void release(Who who) {
        ServerPlayer p = who.owner();
        LateImages.IMAGES.fill(p);
        Run.drop(p);
        // Themselves, standing exactly as they were.
        Run.stood(p);
        Casts.start(new Flinch(p, ready(who).path, who.frame()));
    }

    @Override public void after(Who who, int tick) {
        ServerPlayer p = who.owner();
        Scene s = scenes.get(p.getUUID());
        if (s == null) return;
        if (tick > 0) s.foe.comes(p, who.frame(), 1.8, RedshiftMotion.AWAKENED + tick, RedshiftMotion.AWAKENED + THROUGH);
        if (tick == THROUGH && s.foe.here()) {
            Vec3 at = who.frame().add(0, 1.1, 0);
            sound(p, at, SoundEvents.PLAYER_ATTACK_NODAMAGE, 1.4F, .6F);
            sound(p, at, RedshiftSounds.THROUGH, 1, .7F);
        }
        // It goes home, and whoever threw that is in the way of it.
        if (tick >= SETS_OFF && !s.struck && who.danger()) {
            s.struck = true;
            for (LivingEntity t : StyleHits.foes(p, who.frame().add(0, 1, 0), 4)) if (Casts.foe(p, t)) Danger.strike(p, t, p.damageSources().playerAttack(p), 6);
        }
    }

    /** Out along the way there is, and stopped dead at the end of it, looking back. */
    private static final class Flinch extends Pass {
        private final Vec3 origin;
        Flinch(ServerPlayer p, Paths.Path path, Vec3 origin) {
            super(p);
            this.origin = origin;
            run(path, PACE, false);
            pose(p, ArmPose.RS_LATE, 12);
            sound(p, p.position(), RedshiftSounds.PASS, 1.2F, .8F);
        }
        /** The awakening is what is moving them: nothing they may or may not do now stops it. */
        @Override protected boolean loose() { return true; }
        @Override protected boolean arrived() {
            DeadStop.still(p);
            PowerCombos.face(p, origin.add(0, 1.4, 0));
            Road road = Run.road(p);
            if (road == null || road.images.isEmpty()) return false;
            road = Run.take(p);
            Arrival.start(p, road, Arrival.Kind.STOP, 1.4, Math.max(4, SETS_OFF - since()), RedshiftGeometry.hurry(road.length(), COMES), null);
            return false;
        }
    }

    @Override public void over(ServerPlayer p, boolean whole) { scenes.remove(p.getUUID()); }

    // ---- Seen

    /** On them from the side the blow comes from. */
    @Override public Ultimates.Cam charging(Who who, int ticks) {
        return Ultimates.Cam.of(who.frame(), who.facing()).key(0, 3.1, 2.1, 1.1, .3, 0, 1.2).key(ticks - 8, 2.3, 1.9, 1.3, .2, 0, 1.35).key(ticks, 2.1, 1.9, 1.35, .3, 0, 1.35);
    }
    /** It stays with what is left there until the blow has gone through it; then out after them, to look back over their shoulder. */
    @Override public Ultimates.Cam releasing(Who who, int hold) {
        Scene s = ready(who);
        Vec3 f = who.facing(), side = new Vec3(-f.z, 0, f.x), o = who.frame(), mid = o.add(0, 1.35, 0);
        Vec3 near = o.add(f.scale(2.1)).add(side.scale(1.9)).add(0, 1.35, 0);
        double length = s.path.length();
        Ultimates.Cam cam = Ultimates.Cam.of(o, f).key(0, near, mid).key(THROUGH + 3, near.add(side.scale(.5)).add(0, .2, 0), mid);
        if (length < 6) return cam.key(hold, near.add(side), mid);
        Vec3 end = s.path.at(length), way = s.path.way(length).multiply(1, 0, 1);
        way = way.lengthSqr() < 1e-4 ? f.scale(-1) : way.normalize();
        Vec3 right = new Vec3(-way.z, 0, way.x), over = end.add(way.scale(2.3)).add(right.scale(1)).add(0, 1.95, 0);
        int there = THROUGH + 3 + 10;
        return cam.key(THROUGH + 8, s.path.at(length * .5).add(0, 2.6, 0), mid).key(there, over, mid).key(SETS_OFF + COMES, over.add(way.scale(.3)), mid.lerp(end.add(0, 1.4, 0), .3))
                .key(hold, end.add(way.scale(2.6)).add(right.scale(1.5)).add(0, 1.7, 0), end.add(0, 1.3, 0));
    }
}

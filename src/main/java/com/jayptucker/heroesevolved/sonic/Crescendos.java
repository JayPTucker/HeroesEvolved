package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sonic.Note.Kind;
import com.jayptucker.heroesevolved.sonic.SonicMoves.Hands;
import com.jayptucker.heroesevolved.sonic.SonicMoves.Move;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.sonic.SonicMoves.*;

/**
 * Crescendo: every note they've left, all together, and then they're gone. Held, the rings are timed so that they all get to where
 * they're looking at the same moment.
 */
final class Crescendos {
    private Crescendos() {}

    static boolean press(ServerPlayer p, Press how) {
        if (Notes.left(p).isEmpty()) return false;
        switch (how) {
            case TAP -> { pose(p, ArmPose.SONIC_GATHER, SonicGeometry.BUILD + 10); Casts.start(new Building(p)); }
            case AIR -> Casts.start(new Slam(p));
            case SPRINT -> Casts.start(new Ride(p));
            case SNEAK -> stop(p);
            case DODGE -> { return through(p); }
        }
        return true;
    }

    /** One note's last ring (or its rings), as hard as it can. {@code wait}: how many ticks before it goes. */
    private static void sound(ServerPlayer p, Note n, double wait, int rings, float loud, double reach) {
        boolean goes = has(p, SonicSkills.DA_CAPO) && n.on == null && n.kind != Kind.STUCK;
        Vec3 at = n.at;
        Kind was = n.kind;
        double left = n.stops - n.phase;
        n.hard = true; n.loud = Math.max(loud, n.loud); n.kept = n.again = true;
        n.rate = SonicGeometry.CRESCENDO_RATE;
        Notes.turn(n, SonicGeometry.OUT, reach, SonicGeometry.PERIOD, (rings - 1) * SonicGeometry.PERIOD + 1);
        n.phase = -wait * SonicGeometry.CRESCENDO_RATE;
        Notes.tell(n);
        // Da Capo: they aren't used up. They go on, from the beginning.
        if (goes) after(p, (int) (wait + reach / SonicGeometry.SPEED / SonicGeometry.CRESCENDO_RATE) + 4, () -> {
            if (Notes.out(p) >= Notes.NOTES.capacity(p)) return;
            Note next = new Note(p, was, at, Math.max(80, left));
            next.again = true;
            Notes.put(next);
        });
    }
    /** Full Choir: every friend near enough is a note as well. */
    private static void choir(ServerPlayer p, Vec3 meets, double most, int rings, float loud, double reach) {
        if (!has(p, SonicSkills.FULL_CHOIR)) return;
        for (LivingEntity f : Casts.friends(p, p.position(), 16, false)) {
            Note n = Note.once(p, Kind.ECHO, f.position().add(0, 1, 0));
            n.stops = (rings - 1) * SonicGeometry.PERIOD + 1;
            n.hard = true; n.loud = loud; n.reach = reach; n.rate = SonicGeometry.CRESCENDO_RATE;
            if (meets != null) n.phase = -(most - n.base.subtract(meets).horizontalDistance()) / SonicGeometry.SPEED;
            Notes.put(n);
        }
    }
    private static void letGo(ServerPlayer p, ArmPose pose, float shake) {
        pose(p, pose, 18);
        SonicService.voice(p, true);
        SonicMoves.sound(p, p.getEyePosition(), com.jayptucker.heroesevolved.sounds.ModSounds.SONIC_CRY.get(), 1.3F, .85F);
        SonicMoves.sound(p, p.getEyePosition(), SoundEvents.BELL_RESONATE, 1.5F, .6F);
        CameraShakePayload.sendAround(p.serverLevel(), p.getEyePosition(), 24, shake, 12);
        SonicHidden.shouted(p);
    }
    /** All of them now, and them as well. */
    static void all(ServerPlayer p) {
        for (Note n : Notes.left(p)) sound(p, n, 0, 1, 1, SonicGeometry.REACH);
        choir(p, null, 0, 1, 1, SonicGeometry.REACH);
        Note me = Notes.voice(p);
        me.hard = true; me.rate = SonicGeometry.CRESCENDO_RATE; Notes.tell(me);
        SonicGeometry.show(p.serverLevel(), Piece.NOTE_ENCORE, p.position(), p.position(), 2, p);
        letGo(p, ArmPose.SONIC_RELEASE, .35F);
    }
    /** Built: every ring gets to {@code meets} at the same moment, and there are more of them the longer it took. */
    static void meet(ServerPlayer p, Vec3 meets, double built) {
        List<Note> left = Notes.left(p);
        int rings = 1 + (int) Math.round(built * 3);
        float loud = (float) (1 + built * .5);
        double most = p.position().subtract(meets).horizontalDistance();
        for (Note n : left) most = Math.max(most, n.base.subtract(meets).horizontalDistance());
        double reach = Math.clamp(most + 4, SonicGeometry.REACH, 30);
        for (Note n : left) sound(p, n, (most - n.base.subtract(meets).horizontalDistance()) / SonicGeometry.SPEED / SonicGeometry.CRESCENDO_RATE, rings, loud, reach);
        choir(p, meets, most, rings, loud, reach);
        Note me = Notes.voice(p);
        me.hard = true; me.loud = loud; me.rate = SonicGeometry.CRESCENDO_RATE; me.reach = reach; me.stops = (rings - 1) * SonicGeometry.PERIOD + 1;
        me.phase = -(most - me.base.subtract(meets).horizontalDistance()) / SonicGeometry.SPEED;
        Notes.tell(me);
        SonicGeometry.show(p.serverLevel(), Piece.NOTE_MEETS, meets, meets, most / SonicGeometry.SPEED / SonicGeometry.CRESCENDO_RATE, null);
        letGo(p, ArmPose.SONIC_RELEASE, (float) (.35 + built * .4));
    }

    /** They're drawing it all in. Let go before it's a hold, and it's now. */
    private static final class Building extends Hands {
        Building(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            if (Notes.left(p).isEmpty()) return false;
            boolean held = held(Move.CRESCENDO);
            if (age < Press.HOLD) { if (held) return true; all(p); return false; }
            double built = Math.min(1, (age - Press.HOLD) / (double) (SonicGeometry.BUILD - Press.HOLD));
            Vec3 at = target();
            if (!held || age >= SonicGeometry.BUILD) { meet(p, at, built); return false; }
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 4, 1, false, false, false));
            if (age % 10 == 0) pose(p, ArmPose.SONIC_GATHER, SonicGeometry.BUILD + 10);
            if (age % 3 == 0) SonicGeometry.show(level, Piece.SONIC_GATHER, p.position(), at, .05 + built, p);
            if (age % 5 == 0) SonicMoves.sound(p, p.getEyePosition(), SoundEvents.AMETHYST_BLOCK_CHIME, .8F, (float) (.5 + built * 1.5));
            return true;
        }
        private Vec3 target() { return SonicGeometry.base(level, spot(p, SonicGeometry.MEETS), 12); }
    }

    /** From above, straight down: every ring starts where they land. */
    private static final class Slam extends Hands {
        final double from;
        Slam(ServerPlayer p) {
            super(p); from = p.getY();
            StyleMotion.push(p, new Vec3(0, .25, 0));
            pose(p, ArmPose.SONIC_DIVE, 30);
        }
        @Override protected boolean tick() {
            p.resetFallDistance();
            if (age < 3) return true;
            if (p.onGround() || p.verticalCollisionBelow || p.isInWater() || age > 60) { if (age <= 60) lands(); return false; }
            StyleMotion.push(p, new Vec3(p.getDeltaMovement().x * .3, -1.9, p.getDeltaMovement().z * .3));
            if (age % 8 == 0) pose(p, ArmPose.SONIC_DIVE, 14);
            return true;
        }
        private void lands() {
            StyleMotion.cushion(p, 10);
            Vec3 at = p.position().add(0, .5, 0);
            int i = 0;
            for (Note n : Notes.left(p)) { n.on = null; n.at = at; n.base = SonicGeometry.base(level, at, 3); if (n.kind != Kind.SUNG) n.kind = Kind.SUNG; sound(p, n, i++ * 3, 1, 1.15F, SonicGeometry.REACH); }
            choir(p, null, 0, 1, 1, SonicGeometry.REACH);
            double hurt = Math.min(6, (from - p.getY()) * .5);
            for (LivingEntity t : foes(p, at, 3.5)) { SonicService.hit(p, t, (float) (4 + tier(p) + hurt)); Casts.move(t, t.position().subtract(at).multiply(1, 0, 1).normalize().scale(.6).add(0, .5, 0)); }
            SonicGeometry.show(level, Piece.SONIC_LANDING, p.position(), p.position(), 4, null);
            SonicMoves.sound(p, at, SoundEvents.MACE_SMASH_GROUND, 1, .8F);
            letGo(p, ArmPose.SONIC_LANDED, .5F);
        }
    }

    /** They ride the front of it. Whoever's in the way comes too, as far as the side of it. */
    private static final class Ride extends Hands {
        static final int TICKS = 13;
        final Vec3 way, from;
        final Set<UUID> hit = new HashSet<>();
        Ride(ServerPlayer p) {
            super(p); way = StyleHits.level(p); from = p.position();
            for (Note n : Notes.left(p)) sound(p, n, 0, 1, 1, SonicGeometry.REACH);
            choir(p, null, 0, 1, 1, SonicGeometry.REACH);
            StyleMotion.dash(p, way.scale(SonicGeometry.RIDES / TICKS), .06, TICKS, TICKS + 4, false, false);
            SonicGeometry.show(level, Piece.NOTE_RIDE, from, from.add(way.scale(SonicGeometry.RIDES)), TICKS, p);
            letGo(p, ArmPose.SONIC_RIDE, .3F);
        }
        @Override protected boolean tick() {
            for (LivingEntity t : foes(p, p.position().add(way).add(0, 1, 0), 2.4)) {
                if (!hit.add(t.getUUID())) continue;
                SonicService.hit(p, t, 6 + 1.2F * tier(p));
                Vec3 side = StyleHits.right(way);
                Casts.move(t, side.scale(t.position().subtract(p.position()).dot(side) >= 0 ? .8 : -.8).add(way.scale(.6)).add(0, .35, 0));
            }
            return age < TICKS;
        }
        @Override protected void end() { StyleMotion.cushion(p, 20); Notes.voice(p); }
    }

    /** Everything stops: the rings, where they've got to, and everybody who was walking to a hum, or standing in one. */
    static void stop(ServerPlayer p) {
        pose(p, ArmPose.SONIC_HUSH, 24);
        for (LivingEntity t : Notes.luredTo(p)) hold(t, SonicGeometry.STOPS);
        for (LivingEntity t : foes(p, p.position(), 32)) if (Notes.inRing(p, t)) hold(t, SonicGeometry.STOPS);
        Notes.stop(p, SonicGeometry.STOPS);
        SonicGeometry.show(p.serverLevel(), Piece.NOTE_ENCORE, p.position(), p.position(), -2, p);
        SonicMoves.sound(p, p.position(), SoundEvents.BEACON_DEACTIVATE, .9F, 1.6F);
        SonicMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_FALL, 1, .5F);
    }

    /** All of it, through whoever just swung. */
    private static boolean through(ServerPlayer p) {
        LivingEntity t = attacker(p, 8);
        if (t == null) return false;
        List<Note> left = Notes.left(p);
        Vec3 mid = middle(t);
        SonicGeometry.show(p.serverLevel(), Piece.SONIC_SHRIEK, SonicGeometry.mouth(p, 1), mid, 1.2, p);
        for (Note n : left) { SonicGeometry.show(p.serverLevel(), Piece.SONIC_SHRIEK, n.at, mid, 1, null); Notes.end(n, false); }
        SonicService.hit(p, t, 4 + tier(p));
        Notes.cross(p, t, left.size() + 1);
        Casts.move(t, mid.subtract(p.getEyePosition()).multiply(1, 0, 1).normalize().scale(1.1).add(0, .35, 0));
        letGo(p, ArmPose.SONIC_ANSWER, .4F);
        return true;
    }
}

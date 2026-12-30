package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sonic.Note.Kind;
import com.jayptucker.heroesevolved.sonic.SonicMoves.Hands;
import com.jayptucker.heroesevolved.sonic.SonicMoves.Move;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.sonic.SonicMoves.*;

/**
 * Canary Cry. One note, and it hangs where it lands. Held, it's the scream, and every note it goes past sings twice as fast. In the
 * air it's down, and up they go; on the run it's sung ahead of them; crouching it's a hum, and things come to it; after a dodge it's
 * right in their face, and it stays there.
 */
final class Cries {
    /** When each of them was last crouching: a cry just after is braced for. */
    private static final Map<UUID, Long> CROUCHED = new HashMap<>();
    private Cries() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case TAP -> cry(p, true);
            case SPRINT -> ahead(p);
            case AIR -> jump(p);
            case SNEAK -> hum(p);
            case DODGE -> face(p);
        };
    }
    static float damage(int tier) { return 4 + 1.2F * tier; }

    private static boolean braced(ServerPlayer p) { return has(p, SonicSkills.BRACED_VOICE) && now(p) - CROUCHED.getOrDefault(p.getUUID(), -1000L) <= 10; }
    private static long now(ServerPlayer p) { return Notes.now(p); }

    /** One note, thrown. Duet's two; High C goes through everybody. */
    static boolean cry(ServerPlayer p, boolean mayHold) {
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle().normalize();
        boolean high = has(p, SonicSkills.HIGH_C), braced = braced(p);
        double reach = high ? SonicGeometry.HIGH_C : SonicGeometry.CRY;
        var clip = p.level().clip(new ClipContext(eye, eye.add(aim.scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double far = clip.getType() == HitResult.Type.MISS ? reach : clip.getLocation().distanceTo(eye);
        float hurt = damage(tier(p)) * SonicHidden.pinDrop(p);
        LivingEntity first = null;
        for (LivingEntity t : along(p, eye, aim, far)) {
            SonicService.hit(p, t, hurt);
            if (braced) Casts.hurl(p, t, aim.multiply(1, 0, 1).normalize().scale(1.25).add(0, .3, 0), 2);
            else Casts.move(t, aim.scale(.5).add(0, .12, 0));
            first = t;
            if (!high) break;
        }
        Vec3 lands = first != null && !high ? middle(first) : eye.add(aim.scale(far)).subtract(aim.scale(clip.getType() == HitResult.Type.MISS ? 0 : .5));
        // Shown first, so the voice leaves the mouth where this gesture puts it.
        pose(p, braced ? ArmPose.SONIC_BRACED : ArmPose.SONIC_CRY, 14);
        SonicGeometry.show(p.serverLevel(), Piece.SONIC_CRY, SonicGeometry.mouth(p, 1), lands, high ? .6 : braced ? 1.35 : 1, p);
        SonicService.voice(p, false);
        SonicService.kickDust(p.serverLevel(), eye, aim, Math.min(far, eye.distanceTo(lands)), 3);
        CameraShakePayload.sendAround(p.serverLevel(), eye, 10, .12F, 5);
        Notes.voice(p);
        Vec3 side = new Vec3(-aim.z, 0, aim.x).normalize();
        boolean fed = has(p, SonicSkills.FEEDBACK_LOOP) && Walls.through(p, eye, lands);
        if (fed || has(p, SonicSkills.DUET)) {
            Notes.sing(p, clear(p, lands, side.scale(SonicGeometry.DUET)));
            Notes.sing(p, clear(p, lands, side.scale(-SonicGeometry.DUET)));
        } else Notes.sing(p, lands);
        if (clip.getType() == HitResult.Type.BLOCK) SonicHidden.glass(p, clip.getBlockPos());
        for (int i = 1; i <= far * 2 && i < 96; i++) SonicService.shatter(p, p.serverLevel(), net.minecraft.core.BlockPos.containing(eye.add(aim.scale(i * .5))), false, false);
        SonicHidden.criedAt(p, eye, aim, far);
        if (!braced) SonicService.recoil(p, .45);
        if (mayHold) Casts.start(new Breath(p));
        return true;
    }
    /** Off to one side of a place, as far as there's room. */
    private static Vec3 clear(ServerPlayer p, Vec3 at, Vec3 off) {
        var hit = p.level().clip(new ClipContext(at, at.add(off), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS ? at.add(off) : hit.getLocation().subtract(off.normalize().scale(.4));
    }
    static java.util.List<LivingEntity> along(ServerPlayer p, Vec3 eye, Vec3 aim, double far) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(eye, eye.add(aim.scale(far))).inflate(2), t -> {
            if (t == p || !t.isAlive() || !SonicService.canHit(p, t)) return false;
            Vec3 to = middle(t).subtract(eye);
            double on = Math.clamp(to.dot(aim), 0, far + .5);
            return to.dot(aim) > -.3 && to.subtract(aim.scale(on)).length() < SonicGeometry.CRY_WIDE + t.getBbWidth() / 2;
        }).stream().sorted(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(p))).toList();
    }

    /** They've sung it. If the key's still down, they haven't stopped. */
    private static final class Breath extends Hands {
        Breath(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            if (!held(Move.CRY)) return false;
            if (age < Press.HOLD) return true;
            Casts.start(new Scream(p));
            return false;
        }
    }
    /** The scream: whoever's in front of it, and every note it goes past sings twice as fast. */
    static final class Scream extends Hands {
        Vec3 aim = Vec3.ZERO, eye = Vec3.ZERO; double far;
        Scream(ServerPlayer p) { super(p); SonicService.voiceState(p, true); look(); }
        void look() {
            eye = p.getEyePosition(); aim = p.getLookAngle().normalize();
            var clip = p.level().clip(new ClipContext(eye, eye.add(aim.scale(SonicGeometry.SCREAM_REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            far = clip.getType() == HitResult.Type.MISS ? SonicGeometry.SCREAM_REACH : clip.getLocation().distanceTo(eye);
        }
        @Override protected boolean tick() {
            if (age > 1 && !held(Move.CRY) || age > SonicGeometry.SCREAM || p.isUnderWater()) return false;
            look();
            if (age % 8 == 1) pose(p, ArmPose.SONIC_SCREAM, 14);
            if (age % 20 == 0) SonicService.voiceState(p, true);
            if (age % 2 == 1) SonicGeometry.show(level, Piece.SONIC_SCREAM, SonicGeometry.mouth(p, 1), eye.add(aim.scale(far)), 1, p);
            if (age % 20 == 1) { Notes.voice(p); SonicHidden.noise(p); }
            if (age % 10 == 0) {
                if (!OverexertionService.drain(p, 5)) return false;
                CameraShakePayload.sendAround(level, eye, 8, .08F, 11);
                SonicService.kickDust(level, eye, aim, far, 2);
                int n = 0;
                for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(far + 1), t -> SonicService.canHit(p, t))) {
                    Vec3 to = middle(t).subtract(eye);
                    if (to.length() > far + .5 || to.normalize().dot(aim) < SonicGeometry.SCREAM_CONE || !p.hasLineOfSight(t) || ++n > 32) continue;
                    SonicService.hit(p, t, 2 + .3F * tier(p));
                    Casts.move(t, t.getDeltaMovement().add(aim.scale(.3)).add(0, .05, 0));
                }
            }
            // Pointed down, and it holds them up (Level 10). Otherwise it only ever pushes them back.
            if (aim.y < -.75 && !p.onGround() && level(p) >= 10) {
                StyleMotion.push(p, p.getDeltaMovement().multiply(.9, 0, .9).add(aim.x * -.02, .02 + .05 * Math.sin(age * .5), aim.z * -.02));
                p.resetFallDistance();
            } else if (p.onGround() ? age % 3 == 0 : age % 10 == 0) SonicService.recoil(p, p.onGround() ? .2 : .32);
            return true;
        }
        @Override protected void end() {
            SonicService.voiceState(p, false);
            StyleMotion.cushion(p, 40);
            com.jayptucker.heroesevolved.network.ArmPosePayload.clear(p);
        }
    }
    static boolean screaming(ServerPlayer p) { return Casts.running(p, Scream.class) != null; }
    /** How much faster a note of theirs goes for the scream that's on it, or for a friend flying it about. */
    static double faster(ServerPlayer p, Note n) {
        Scream s = Casts.running(p, Scream.class);
        double k = 1;
        if (s != null && n.kind != Kind.SELF) {
            Vec3 to = n.at.subtract(s.eye);
            double on = Math.clamp(to.dot(s.aim), 0, s.far + 1);
            if (to.subtract(s.aim.scale(on)).length() < SonicGeometry.SCREAM_NEAR) k = 2;
        }
        return k * SonicPartners.faster(n);
    }

    /** Straight down: up they go, and the note's where they were. */
    private static boolean jump(ServerPlayer p) {
        Vec3 from = p.position();
        pose(p, ArmPose.SONIC_VAULT, 16);
        Vec3 v = p.getDeltaMovement();
        StyleMotion.push(p, new Vec3(v.x * 1.1, 1.02, v.z * 1.1));
        p.resetFallDistance();
        StyleMotion.cushion(p, 200);
        Vec3 g = SonicGeometry.base(p.level(), from.add(0, .2, 0), 6);
        SonicGeometry.show(p.serverLevel(), Piece.SONIC_VAULT, from, g, 1, p);
        SonicService.voice(p, true);
        Notes.sing(p, from.add(0, .8, 0));
        for (LivingEntity t : foes(p, g.add(0, .5, 0), 3)) { SonicService.hit(p, t, damage(tier(p)) * .6F); Casts.move(t, middle(t).subtract(g).multiply(1, 0, 1).normalize().scale(.6).add(0, .3, 0)); }
        return true;
    }
    /** Sung on ahead of them as they run. */
    private static boolean ahead(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), way = StyleHits.level(p);
        var clip = p.level().clip(new ClipContext(eye, eye.add(way.scale(SonicGeometry.AHEAD_OF)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double far = clip.getLocation().distanceTo(eye);
        for (LivingEntity t : along(p, eye, way, far)) { SonicService.hit(p, t, damage(tier(p)) * .85F); Casts.move(t, way.scale(.5).add(0, .15, 0)); }
        Vec3 at = eye.add(way.scale(Math.max(1, far - .4))).add(0, -.4, 0);
        pose(p, ArmPose.SONIC_AHEAD, 12);
        SonicGeometry.show(p.serverLevel(), Piece.SONIC_CRY, SonicGeometry.mouth(p, 1), at, .8, p);
        SonicService.voice(p, false);
        Notes.voice(p);
        Notes.sing(p, at);
        return true;
    }
    /** A hum. They come to it, and it doesn't hurt. */
    private static boolean hum(ServerPlayer p) {
        Vec3 at = spot(p, 20);
        Note n = Notes.put(new Note(p, Kind.HUM, at, SonicGeometry.SUNG));
        pose(p, ArmPose.SONIC_HUM, 20);
        SonicGeometry.show(p.serverLevel(), Piece.NOTE_SENT, SonicGeometry.mouth(p, 1), n.at, 1, p);
        sound(p, p.position(), SoundEvents.NOTE_BLOCK_BASS.value(), 1.2F, .6F);
        sound(p, at, SoundEvents.NOTE_BLOCK_HARP.value(), .9F, .6F);
        return true;
    }
    /** From a hand's breadth away, and it stays on them. */
    private static boolean face(ServerPlayer p) {
        LivingEntity t = attacker(p, SonicGeometry.IN_THE_FACE);
        if (t == null) return false;
        Vec3 way = t.position().subtract(p.position()).multiply(1, 0, 1).normalize();
        pose(p, ArmPose.SONIC_FACE, 14);
        SonicGeometry.show(p.serverLevel(), Piece.SONIC_CRY, SonicGeometry.mouth(p, 1), t.getEyePosition(), 1.2, p);
        SonicService.voice(p, true);
        SonicService.hit(p, t, damage(tier(p)) * 1.15F);
        Casts.move(t, way.scale(.35).add(0, .15, 0));
        t.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 30, 3, false, false));
        t.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WEAKNESS, 30, 1, false, false));
        CameraShakePayload.sendAround(p.serverLevel(), t.position(), 8, .2F, 6);
        Notes.voice(p);
        Notes.put(new Note(p, Kind.STUCK, middle(t), SonicGeometry.STUCK).on(t));
        return true;
    }

    /** Every tick, for anybody with the power. */
    static void each(ServerPlayer p) { if (p.isShiftKeyDown() && p.onGround()) CROUCHED.put(p.getUUID(), now(p)); }
    static void crouched(ServerPlayer p) { CROUCHED.put(p.getUUID(), now(p)); }
    static void forget(ServerPlayer p) { CROUCHED.remove(p.getUUID()); }
    static void clear() { CROUCHED.clear(); }
}

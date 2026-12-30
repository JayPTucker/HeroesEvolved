package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.progression.EvolutionTrials;
import com.jayptucker.heroesevolved.sounds.PowerCue;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.*;
import static com.jayptucker.heroesevolved.heavyweight.HeavyweightService.*;

/**
 * Got It: open hands, and whatever comes at them next is held. With the key kept down what is carried is a shield; under
 * them in the air it takes the landing; on the run it is a plough; on one knee it is a roof.
 */
final class GotIt {
    /** How long a caught shot is kept before it is dropped, and how many a pair of hands holds. */
    private static final int KEPT = 240, MOST = 12;
    static final double DRAIN = 3;
    /** Whatever You've Got: how long it goes on. */
    static final int ALL_TICKS = 40;

    /** A shot closed in a fist: what it was, to be thrown again. */
    private record Shot(EntityType<?> type, CompoundTag tag, boolean hot) {}
    private static final class Fist { final ServerPlayer p; final List<Shot> shots = new ArrayList<>(); long until; Fist(ServerPlayer p) { this.p = p; } }
    private static final Map<UUID, Fist> FISTS = new HashMap<>();

    private GotIt() {}

    static boolean press(ServerPlayer p, Press how) {
        if (Casts.running(p, Hold.class) != null || Casts.running(p, Ready.class) != null) return false;
        return switch (how) {
            case TAP -> { Casts.start(new Ready(p)); yield true; }
            case AIR -> needs(p, Way.UNDER);
            case SPRINT -> needs(p, Way.PLOUGH);
            case SNEAK -> needs(p, Way.ROOF);
            case DODGE -> squeeze(p);
        };
    }
    private static boolean needs(ServerPlayer p, Way way) {
        if (Load.tool(p) == null) { say(p, "heavyweight.heroesevolved.empty"); return false; }
        Casts.start(new Hold(p, way));
        return true;
    }

    // ---- Catching

    /** Hands open, for a second; with the key still down and something on their shoulder it comes round in front. */
    static final class Ready extends Casts.Cast {
        private final boolean everything;
        private int caught;
        Ready(ServerPlayer p) { super(p, NewPowers.HEAVYWEIGHT); everything = has(p, "whatever_youve_got"); }
        private int lasts() { return everything ? ALL_TICKS : CATCH_TICKS; }
        @Override protected boolean tick() {
            if (age == 1) {
                pose(p, ArmPose.HEAVY_READY, lasts() + 2);
                flag(p, READY, true);
                show(p, Piece.HEAVY_CATCH, hands(p), hands(p).add(p.getLookAngle()), 1, p, 0);
                sound(p, p.position(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), .8F, 1.2F);
            }
            if (age == Press.HOLD && Press.held(p, Move.GOT.key) && Load.tool(p) != null && caught == 0) { Casts.start(new Hold(p, Way.SHIELD)); return false; }
            Vec3 chest = StyleHits.chest(p);
            for (Projectile shot : Shots.near(p, chest, 7)) {
                if (Shots.meets(shot, chest, 1.7) == null || !hold(p, shot)) continue;
                if (++caught >= (everything ? MOST : 1)) { finish(); return false; }
            }
            if (age < lasts()) return true;
            finish();
            return false;
        }
        private void finish() { if (everything && caught > 0) throwBack(p); }
        /** A catch is being answered: two of them with their hands open would catch each other's answers without end. */
        private static boolean answering;
        /** A blow with somebody behind it: they are what is caught. */
        boolean blow(LivingEntity by) {
            caught++;
            Vec3 at = Casts.centre(by), dir = StyleHits.level(p);
            show(p, Piece.HEAVY_CATCH, hands(p), at, 1, p, 1);
            pose(p, ArmPose.HEAVY_CAUGHT, 14);
            sound(p, at, cue(PowerCue.IMPACT), 1, 1.2F);
            shake(p, at, 6, .4F, 5);
            EvolutionTrials.advance(p, NewPowers.HEAVYWEIGHT);
            if (!everything && Load.refuses(p, by, false) == null && Load.fits(p, Weighing.of(by))) Load.take(p, by, false);
            else {
                answering = true;
                try { strike(p, by, damage(p, 3), dir, Load.weight(p)); } finally { answering = false; }
                Casts.hurl(p, by, dir.scale(.9 * HeavyweightService.shove(Load.weight(p))).add(0, .25, 0), damage(p, 2));
            }
            if (!everything) stop();
            return true;
        }
        @Override protected void end() { flag(p, READY, false); ArmPosePayload.clearIf(p, ArmPose.HEAVY_READY); }
    }

    /** Closes a hand round a shot in the air. */
    private static boolean hold(ServerPlayer p, Projectile shot) {
        if (shot instanceof FishingHook || shot.isRemoved()) return false;
        Vec3 at = shot.position();
        CompoundTag tag = shot.saveWithoutId(new CompoundTag());
        tag.remove("UUID"); tag.remove("Owner"); tag.remove("inGround"); tag.remove("inBlockState"); tag.remove("Passengers");
        Fist fist = FISTS.computeIfAbsent(p.getUUID(), id -> new Fist(p));
        boolean hot = shot instanceof AbstractHurtingProjectile || shot.isOnFire();
        fist.shots.add(new Shot(shot.getType(), tag, hot));
        fist.until = p.serverLevel().getGameTime() + KEPT;
        shot.discard();
        fists(p);
        pose(p, ArmPose.HEAVY_CAUGHT, 14);
        show(p, Piece.HEAVY_CATCH, hands(p), at, 1, p, 1);
        sound(p, at, cue(PowerCue.IMPACT), .8F, 1.35F);
        sound(p, at, SoundEvents.ARROW_HIT, .7F, .7F);
        EvolutionTrials.advance(p, NewPowers.HEAVYWEIGHT);
        return true;
    }
    private static void fists(ServerPlayer p) {
        Fist fist = FISTS.get(p.getUUID());
        flag(p, FIST, fist != null && !fist.shots.isEmpty());
        flag(p, FIST_HOT, fist != null && fist.shots.stream().anyMatch(Shot::hot));
    }
    /** Throws every caught shot back where they look, harder than it came. False if there is none. */
    static boolean throwBack(ServerPlayer p) {
        Fist fist = FISTS.remove(p.getUUID());
        if (fist == null || fist.shots.isEmpty()) return false;
        fists(p);
        pose(p, ArmPose.HEAVY_THROW, 16);
        Vec3 from = hands(p).add(p.getLookAngle().scale(.6)), to = aim(p, 48);
        LivingEntity foe = StyleHits.aimed(p, 48, 1.2);
        if (foe != null) to = Casts.centre(foe).add(0, foe.distanceTo(p) * .02, 0);
        Vec3 dir = to.subtract(from).normalize();
        for (int i = 0; i < fist.shots.size(); i++) {
            Shot s = fist.shots.get(i);
            if (!(s.type.create(p.serverLevel()) instanceof Projectile shot)) continue;
            shot.load(s.tag);
            shot.setUUID(UUID.randomUUID());
            double spread = i == 0 ? 0 : .07;
            Vec3 way = dir.add((i * .618 % 1 - .5) * 2 * spread, (i * .381 % 1 - .5) * 2 * spread, (i * .271 % 1 - .5) * 2 * spread).normalize();
            shot.setPos(from.x, from.y, from.z);
            shot.setDeltaMovement(way.scale(Math.max(2.2, new Vec3(s.tag.getList("Motion", 6).getDouble(0), s.tag.getList("Motion", 6).getDouble(1), s.tag.getList("Motion", 6).getDouble(2)).length() * 1.25)));
            if (shot instanceof AbstractArrow arrow) { arrow.setBaseDamage(arrow.getBaseDamage() * (1.4 + BLOW * Load.weight(p))); arrow.pickup = AbstractArrow.Pickup.DISALLOWED; }
            p.serverLevel().addFreshEntity(shot);
            Shots.turn(shot, way, p);
        }
        show(p, Piece.HEAVY_PATH, from, from.add(dir.scale(6)), 1, null, 1);
        sound(p, from, cue(PowerCue.CAST), 1, 1.2F);
        return true;
    }

    // ---- What they carry, turned to it

    enum Way { SHIELD, UNDER, PLOUGH, ROOF }

    static final class Hold extends Casts.Cast {
        final Way way;
        private Load.Held h;
        private final double top;
        private double fell;
        private final Set<UUID> hit = new HashSet<>();
        Hold(ServerPlayer p, Way way) { super(p, NewPowers.HEAVYWEIGHT); this.way = way; h = Load.tool(p); top = p.getY(); }
        boolean walks() { return way == Way.SHIELD && has(p, "walk_with_me"); }

        @Override protected boolean tick() {
            if (h == null || !Load.of(p).contains(h)) { h = Load.tool(p); if (h == null) return false; turned(); }
            if (age == 1) {
                turned();
                pose(p, switch (way) { case SHIELD -> ArmPose.HEAVY_SHIELD; case UNDER -> ArmPose.HEAVY_FALL; case PLOUGH -> ArmPose.HEAVY_PLOUGH; case ROOF -> ArmPose.HEAVY_ROOF; }, 200);
                flag(p, bit(), true);
                sound(p, p.position(), cue(PowerCue.STRIKE), .9F, .8F);
            }
            if (way == Way.UNDER) return under();
            boolean held = Press.held(p, Move.GOT.key);
            if (!held && age > 10 || way == Way.PLOUGH && age > 10 && (!p.isSprinting() && p.getDeltaMovement().horizontalDistance() < .06 && age > 16 || age > 120)) return false;
            if (age % 5 == 0 && !OverexertionService.drain(p, DRAIN / 4)) return false;
            if (age % 60 == 0) pose(p, way == Way.SHIELD ? ArmPose.HEAVY_SHIELD : way == Way.PLOUGH ? ArmPose.HEAVY_PLOUGH : ArmPose.HEAVY_ROOF, 200);
            if (way == Way.ROOF) p.setDeltaMovement(p.getDeltaMovement().multiply(0, 1, 0));
            if (way == Way.PLOUGH) plough();
            return true;
        }
        private int bit() { return switch (way) { case SHIELD, UNDER -> SHIELD; case PLOUGH -> PLOUGH; case ROOF -> ROOF; }; }
        private void turned() { Load.turn(h, way == Way.UNDER ? HeavyweightGeometry.UNDER : way == Way.ROOF ? OVER : FRONT); }

        /** Pushed ahead of them, it turns everyone in the way aside. */
        private void plough() {
            Vec3 dir = StyleHits.level(p);
            for (LivingEntity t : foes(p, p.position().add(dir.scale(1.6)).add(0, 1, 0), 2.2)) {
                Vec3 to = t.position().subtract(p.position());
                if (to.dot(dir) < 0) continue;
                double side = to.x * -dir.z + to.z * dir.x;
                Vec3 out = new Vec3(-dir.z, 0, dir.x).scale(side >= 0 ? .7 : -.7).add(dir.scale(.45));
                if (hit.add(t.getUUID())) { strike(p, t, damage(p, 3.5), out, Load.weight(p)); shake(p, t.position(), 5, .25F, 4); }
                Casts.move(t, out.scale(HeavyweightService.shove(Load.weight(p))).add(0, .22, 0));
            }
        }
        /** Falling with it underneath: it lands first, and all of the fall is in it. */
        private boolean under() {
            fell = Math.max(fell, top - p.getY());
            StyleMotion.cushion(p, 40);
            if (age <= 2 || !p.onGround() && !p.isInWater() && age < 200) {
                if (age > 2) p.setDeltaMovement(p.getDeltaMovement().add(0, -.06, 0));
                return true;
            }
            // Their own game says they have landed before the server has them all the way down.
            Vec3 at = Ground.floor(p.serverLevel(), p.position(), 4);
            double weight = Load.weight(p) + Math.floor(fell / 4);
            pose(p, ArmPose.HEAVY_LAND, 16);
            show(p, Piece.HEAVY_DENT, at, at, Math.min(7, 2 + .25 * weight + fell * .06), null, (int) Math.min(31, weight));
            thud(p, at, weight + 2);
            shake(p, at, 14, .6F, 8);
            for (LivingEntity t : foes(p, at, 2.4 + .1 * weight)) { strike(p, t, damage(p, 3 + Math.min(6, fell * .25), weight), new Vec3(0, -1, 0), weight); Casts.move(t, t.position().subtract(at).multiply(1, 0, 1).normalize().scale(.4).add(0, .35, 0)); }
            Load.Held under = h;
            if (!Load.loose(under, true)) return false;
            if (under.living() != null) { Casts.hurt(p, under.living(), damage(p, 4 + Math.min(12, fell * .6), weight)); OneMore.down(p, under.living(), 40); Throws.pockets(p, under.living()); }
            else if (under.body == null) { Load.spill(under, at); under.heft.discard(); }
            return false;
        }
        @Override protected void end() {
            flag(p, bit(), false);
            Load.home(p);
            ArmPosePayload.clearIf(p, ArmPose.HEAVY_SHIELD); ArmPosePayload.clearIf(p, ArmPose.HEAVY_PLOUGH); ArmPosePayload.clearIf(p, ArmPose.HEAVY_ROOF); ArmPosePayload.clearIf(p, ArmPose.HEAVY_FALL);
        }

        /** Whether what they hold is between {@code body} and where a blow came from. */
        boolean covers(LivingEntity body, Vec3 from, boolean shot) {
            if (way == Way.UNDER || age < 3) return false;
            Vec3 dir = StyleHits.level(p), to = from.subtract(body.getEyePosition());
            if (way == Way.ROOF) return body.distanceTo(p) <= ROOF_RADIUS && (shot || to.normalize().y > .35);
            boolean front = to.multiply(1, 0, 1).normalize().dot(dir) > .25 || to.horizontalDistance() < .6;
            if (body == p) return front;
            // Walk With Me: everybody behind you is behind it.
            Vec3 back = body.position().subtract(p.position());
            return walks() && front && back.dot(dir) < .4 && back.length() < 5 && Math.abs(back.x * -dir.z + back.z * dir.x) < 2.2;
        }
        /** What it kept off them: whoever is being held feels it. */
        void took(Vec3 from, float amount) {
            LivingEntity t = h == null ? null : h.living();
            if (t != null && h.kind == Load.Kind.FOE) Casts.hurt(p, t, amount * .7);
            Vec3 at = h == null ? p.getEyePosition() : h.middle();
            show(p, Piece.HEAVY_KNOCK, at, from, .9, null, 1);
            sound(p, at, SoundEvents.SHIELD_BLOCK, .8F, .7F);
            shake(p, at, 4, .25F, 4);
        }
    }

    // ---- The next blow, in a bare hand

    private static boolean squeeze(ServerPlayer p) {
        LivingEntity at = Press.evaded(p);
        if (at == null) at = StyleHits.aimed(p, 4, 1.6);
        if (at == null) { Casts.start(new Ready(p)); return true; }
        LivingEntity foe = at;
        pose(p, ArmPose.HEAVY_SQUEEZE, 22);
        show(p, Piece.HEAVY_CATCH, hands(p), Casts.centre(foe), 1, p, 1);
        sound(p, Casts.centre(foe), cue(PowerCue.IMPACT), .9F, 1.3F);
        Casts.start(new Casts.Cast(p, NewPowers.HEAVYWEIGHT) {
            @Override protected boolean tick() {
                if (!foe.isAlive() || foe.distanceTo(p) > 6) return false;
                if (age == 1 && !Casts.boss(foe)) Captives.hold(p, foe, Captives.How.HELD, foe instanceof ServerPlayer ? 12 : 22);
                if (age < SQUEEZES + 2) return true;
                Vec3 at = Casts.centre(foe);
                strike(p, foe, damage(p, 5.5), new Vec3(0, -1, 0), Load.weight(p) + 1);
                sound(p, at, SoundEvents.TURTLE_EGG_CRACK, 1, .6F);
                Throws.pockets(p, foe);
                // Down on one knee, in front of you, ready to be picked up.
                OneMore.down(p, foe, foe instanceof ServerPlayer ? 10 : 30);
                return false;
            }
        });
        return true;
    }

    // ---- Asked by the events

    /** A blow or a shot that is about to land on {@code p}: true if their hands were open for it. */
    static boolean catches(ServerPlayer p, DamageSource source) {
        Ready ready = Casts.running(p, Ready.class);
        if (ready == null || Ready.answering || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        if (source.getDirectEntity() instanceof Projectile shot) return hold(p, shot) && !ready.everything ? stopped(ready) : true;
        Entity by = source.getEntity();
        return by != null && by == source.getDirectEntity() && by instanceof LivingEntity t && Casts.foe(p, t) && t.distanceTo(p) < 5 && !source.is(DamageTypeTags.IS_EXPLOSION) && ready.blow(t);
    }
    private static boolean stopped(Ready ready) { ready.stop(); return true; }

    static void tick() {
        if (FISTS.isEmpty()) return;
        for (var e : List.copyOf(FISTS.entrySet())) {
            ServerPlayer p = e.getValue().p;
            if (!p.isRemoved() && p.serverLevel().getGameTime() < e.getValue().until) continue;
            FISTS.remove(e.getKey());
            if (!p.isRemoved()) fists(p);
        }
    }
    static void forget(ServerPlayer p) { FISTS.remove(p.getUUID()); }
    static void clear() { FISTS.clear(); }
}

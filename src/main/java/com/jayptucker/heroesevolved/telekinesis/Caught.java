package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.*;
import static com.jayptucker.heroesevolved.telekinesis.KineticMoves.*;

/**
 * Catch: every empty hand goes up, and whatever's coming stops in the air in front of it, six to a hand. Again, and it all goes where
 * they're looking. Only an empty hand can catch, so somebody with both of theirs full had better move.
 */
final class Caught {
    private Caught() {}
    private static Palm of(ServerPlayer p) { return Casts.running(p, Palm.class); }
    static int count(ServerPlayer p) { Palm palm = of(p); return palm == null ? 0 : palm.held.size(); }
    static boolean up(ServerPlayer p) { Palm palm = of(p); return palm != null && palm.up; }
    static boolean has(Entity e) { return Casts.all(Palm.class).stream().anyMatch(x -> x.held.contains(e)) || Casts.all(Still.class).stream().anyMatch(x -> x.held.contains(e)); }

    static boolean can(ServerPlayer p, Press how) {
        if (how == Press.DODGE) return !coming(p).isEmpty() || count(p) > 0 || attacker(p, 6) != null || refuse(p, "telekinesis.heroesevolved.nobody");
        return FarHands.free(p) != null || refuse(p, "telekinesis.heroesevolved.full");
    }
    static boolean press(ServerPlayer p, Press how) {
        if (how == Press.DODGE) return back(p);
        List<FarHand> hands = FarHands.of(p).stream().filter(FarHand::free).toList();
        if (hands.isEmpty() && FarHands.free(p) == null) return refuse(p, "telekinesis.heroesevolved.full");
        if (hands.isEmpty()) hands = List.of(FarHands.free(p));
        go(new Palm(p, how == Press.SNEAK ? Press.TAP : how, hands));
        return true;
    }
    /** They're up already: it goes where they're looking; or crouched, it all drops. */
    static boolean again(ServerPlayer p, Press how) {
        Palm palm = of(p);
        if (palm == null) return false;
        if (how == Press.SNEAK) { palm.drops(); palm.stop(); return true; }
        if (how == Press.DODGE) { boolean any = back(p); palm.stop(); return any; }
        if (palm.held.isEmpty()) { palm.stop(); return true; }
        palm.sends();
        palm.stop();
        return true;
    }

    /** Whether it's a kind of thing a hand can stop. The big ones want Butterfingers. */
    private static boolean stops(ServerPlayer p, Projectile shot) {
        return !(shot instanceof AbstractHurtingProjectile || shot instanceof ThrownPotion) || KineticSkills.has(p, KineticSkills.BUTTERFINGERS);
    }
    private static List<Projectile> coming(ServerPlayer p) {
        return Shots.near(p, p.getEyePosition(), CATCH_WIDE).stream().filter(s -> stops(p, s) && s.getDeltaMovement().dot(p.getEyePosition().subtract(s.position())) > 0 && !has(s)).limit(MAX_CAUGHT).toList();
    }
    static final class Palm extends Out {
        final List<Entity> held = new ArrayList<>();
        final Map<Entity, Boolean> floated = new HashMap<>();
        final Map<UUID, Long> brushed = new HashMap<>();
        final Press how; final List<FarHand> hands; boolean up = true; int until;
        Palm(ServerPlayer p, Press how, List<FarHand> hands) { super(p); this.how = how; this.hands = hands; }
        int room() { return hands.size() * A_HAND; }
        @Override protected void open() {
            until = how == Press.SPRINT ? CATCH_MOST : CATCH_TAP;
            pose(p, how == Press.SPRINT ? ArmPose.FAR_CATCH_RUN : ArmPose.FAR_CATCH, 16);
            sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, .8F, .7F);
            raise();
        }
        private void raise() {
            int i = 0, n = hands.size();
            for (FarHand h : hands) {
                Vec3 at = palm(i++, n);
                h.freeAt = h.now() + 4;
                if (h.empty()) h.does(FarHand.Doing.CATCHES, at, null, 6);
            }
        }
        /** Where each of them is held up: out in front, side by side, or for somebody falling all the way round. */
        private Vec3 palm(int i, int n) {
            Vec3 f = forward(p), r = StyleHits.right(f), eye = p.getEyePosition();
            if (how == Press.AIR) { double a = i * Math.PI * 2 / n + age * .12; return p.position().add(Math.cos(a) * 1.5, 1.1, Math.sin(a) * 1.5); }
            double out = how == Press.SPRINT ? 2.4 : 1.7, x = n == 1 ? 0 : (i / (n - 1.0) - .5) * Math.min(3.4, n * .95);
            Vec3 look = p.getLookAngle();
            return eye.add(look.scale(out)).add(r.scale(x)).add(0, -.25 - .05 * Math.abs(x), 0);
        }
        @Override protected boolean tick() {
            held.removeIf(e -> !e.isAlive() || e.level() != level);
            if (up) {
                boolean holding = held(Move.CATCH);
                if (holding && age >= Press.HOLD) { until = Math.min(CATCH_MOST, age + 2); if (age % 10 == 0 && !OverexertionService.drain(p, USING * .5)) until = age; }
                if (how == Press.SPRINT && age > 10 && !p.isSprinting() || how == Press.AIR && age > 10 && p.onGround() || age >= until) { up = false; until = age + HANGS; for (FarHand h : hands) h.freeAt = h.now(); }
                else { catches(); if (age % 3 == 0) raise(); if (age % 8 == 0) pose(p, how == Press.SPRINT ? ArmPose.FAR_CATCH_RUN : ArmPose.FAR_CATCH, 14); }
            } else if (held.isEmpty() || age >= until) { drops(); return false; }
            for (int i = 0; i < held.size(); i++) hangs(held.get(i), i);
            return age < 600;
        }
        private void catches() {
            Vec3 eye = p.getEyePosition();
            double wide = how == Press.AIR ? 4.5 : CATCH_RADIUS;
            for (Projectile shot : Shots.near(p, eye, wide + 4)) {
                if (held.size() >= room()) break;
                Vec3 from = shot.position().subtract(eye), next = from.add(shot.getDeltaMovement());
                boolean near = Math.min(from.length(), next.length()) < wide, front = how == Press.AIR || from.normalize().dot(p.getLookAngle()) > -.15;
                if (!near || !front || !stops(p, shot) || held.contains(shot) || from.dot(shot.getDeltaMovement()) >= 0 || !StyleHits.exposed(p, eye, shot.position())) continue;
                hold(shot);
            }
            if (!KineticSkills.has(p, KineticSkills.BUTTERFINGERS)) return;
            for (PrimedTnt tnt : level.getEntitiesOfClass(PrimedTnt.class, p.getBoundingBox().inflate(4), t -> !held.contains(t) && t.getOwner() != p && FarHands.on(t) == null)) if (held.size() < room()) hold(tnt);
            // One that jumps at them hasn't finished jumping.
            for (Spider s : level.getEntitiesOfClass(Spider.class, p.getBoundingBox().inflate(3), s -> !s.onGround() && Casts.foe(p, s) && FarHands.on(s) == null && !FarHands.wriggled(p, s))) {
                FarHand h = hands.stream().filter(FarHand::empty).findFirst().orElse(null);
                if (h == null || held.size() > room() - A_HAND) break;
                h.freeAt = h.now();
                FarHands.take(p, s, false);
            }
        }
        private void hold(Entity e) {
            floated.put(e, e.isNoGravity());
            held.add(e);
            TelekinesisService.floats(e, true);
            show(p, Piece.KINETIC_SHOT, e.position(), e.position().add(e.getDeltaMovement()), 1, e);
            sound(p, e.position(), SoundEvents.AMETHYST_BLOCK_HIT, .5F, 1.7F);
            Fingers.did(p, .03);
        }
        private void hangs(Entity e, int i) {
            Vec3 to = how == Press.AIR ? p.position().add(Math.cos(age * .35 + i * Math.PI * 2 / held.size()) * 2, 1 + .2 * Math.sin(age * .2 + i), Math.sin(age * .35 + i * Math.PI * 2 / held.size()) * 2) : shotSlot(p, i);
            TelekinesisService.floats(e, true);
            // It eases into its place, and slows as it gets there.
            e.setPos(FarHands.swept(e, e.position().lerp(to, how == Press.AIR ? .6 : .35).subtract(e.position())));
            TelekinesisService.setVelocity(e, Vec3.ZERO);
            if (age % 10 == 0) show(p, Piece.KINETIC_SHOT, e.position(), e.position().add(0, 1, 0), 1, e);
            if (how != Press.AIR || age % 2 != 0) return;
            for (LivingEntity t : StyleHits.foes(p, e.position(), .8)) if (level.getGameTime() - brushed.getOrDefault(t.getUUID(), -1000L) > 10) { brushed.put(t.getUUID(), level.getGameTime()); StyleHits.hurt(p, t, 2 + tier(p) * .3F); }
        }
        void sends() {
            Vec3 aim = TelekinesisService.aimAt(p, 48, null);
            for (Entity e : List.copyOf(held)) lets(e, KineticSkills.has(p, KineticSkills.WITH_INTEREST) && e instanceof Projectile s && s.getOwner() instanceof LivingEntity by && by.isAlive() && Casts.foe(p, by) ? Casts.centre(by) : aim);
            held.clear();
            pose(p, ArmPose.FAR_SEND, 14);
            sound(p, p.position(), SoundEvents.WIND_CHARGE_BURST.value(), 1, 1.3F);
        }
        /** It's as heavy as it ever was. */
        void let(Entity e) { TelekinesisService.floats(e, floated.getOrDefault(e, false)); }
        private void lets(Entity e, Vec3 at) { let(e); returns(p, e, at); }
        /** It's yours to pick up. */
        void drops() {
            for (Entity e : List.copyOf(held)) {
                let(e);
                if (e instanceof AbstractArrow a && a.getOwner() != p) a.pickup = a.pickup == AbstractArrow.Pickup.DISALLOWED ? AbstractArrow.Pickup.DISALLOWED : AbstractArrow.Pickup.ALLOWED;
                TelekinesisService.setVelocity(e, new Vec3(0, -.1, 0));
                if (e instanceof Projectile s) s.setOwner(p);
            }
            if (!held.isEmpty()) { pose(p, ArmPose.FAR_DROP, 12); sound(p, p.position(), SoundEvents.CHAIN_FALL, .6F, 1.5F); }
            held.clear();
        }
        @Override protected void end() { drops(); for (FarHand h : hands) if (h.doing == FarHand.Doing.CATCHES) { h.freeAt = h.now(); h.does(FarHand.Doing.WAITS, null, null, 0); } }
    }
    /** That, back. With Interest it's half as hard again, and it doesn't miss whoever fired it. */
    private static void returns(ServerPlayer p, Entity e, Vec3 at) {
        boolean interest = KineticSkills.has(p, KineticSkills.WITH_INTEREST);
        LivingEntity by = e instanceof Projectile s && s.getOwner() instanceof LivingEntity o && Casts.foe(p, o) ? o : null;
        Vec3 way = at.subtract(e.position());
        way = way.lengthSqr() < .01 ? p.getLookAngle() : way.normalize();
        if (e instanceof Projectile s) s.setOwner(p);
        if (interest && e instanceof AbstractArrow a) a.setBaseDamage(a.getBaseDamage() * 1.5);
        if (e instanceof AbstractHurtingProjectile ball) ball.accelerationPower = .1;
        double fast = e instanceof PrimedTnt ? 1.3 : 2.5;
        e.setYRot((float) Math.toDegrees(Math.atan2(way.x, way.z)));
        TelekinesisService.setVelocity(e, way.scale(fast).add(0, e instanceof PrimedTnt ? .15 : 0, 0));
        show(p, Piece.KINETIC_RETURN, e.position(), e.position().add(way.scale(5)), 1, e);
        if (interest && by != null) go(new Homes(p, e, by, fast));
        Fingers.did(p, .02);
    }
    private static final class Homes extends Out {
        final Entity e; final LivingEntity by; final double fast;
        Homes(ServerPlayer p, Entity e, LivingEntity by, double fast) { super(p); this.e = e; this.by = by; this.fast = fast; }
        @Override protected boolean tick() {
            if (!e.isAlive() || !by.isAlive() || by.level() != level || e.getDeltaMovement().lengthSqr() < .2) return false;
            Vec3 want = Casts.centre(by).subtract(e.position()).normalize(), now = e.getDeltaMovement().normalize();
            if (want.dot(now) < -.2) return false;
            TelekinesisService.setVelocity(e, now.lerp(want, .45).normalize().scale(fast));
            return age < 40;
        }
    }
    /** Straight back where it came from: everything on its way to them, and everything they've got. */
    private static boolean back(ServerPlayer p) {
        List<Entity> all = new ArrayList<>(coming(p));
        Palm palm = of(p);
        if (palm != null) { all.addAll(palm.held); for (Entity e : palm.held) palm.let(e); palm.held.clear(); }
        pose(p, ArmPose.FAR_SEND_BACK, 14);
        sound(p, p.position(), SoundEvents.WIND_CHARGE_BURST.value(), 1, 1.5F);
        LivingEntity foe = attacker(p, 6);
        for (Entity e : all) {
            LivingEntity by = e instanceof Projectile s && s.getOwner() instanceof LivingEntity o && o.isAlive() ? o : foe;
            returns(p, e, by != null ? Casts.centre(by) : e.position().subtract(e.getDeltaMovement().scale(4)));
        }
        if (all.isEmpty() && foe != null) {
            // It was a fist. That goes back as well.
            show(p, Piece.KINETIC_SLAP, Casts.centre(foe), Casts.centre(foe).add(forward(p)), 1.2, null);
            Casts.hurt(p, foe, 3 + tier(p) * .7F);
            if (foe.isAlive() && !Casts.boss(foe)) Flung.body(p, foe, forward(p).scale(1.2).add(0, .3, 0), 3 + tier(p) * .4F);
        }
        return !all.isEmpty() || foe != null;
    }

    // ---- Still Air
    /** Off the ground, what reaches them stops: six at most, and it all goes round them. It costs no hands. */
    static final class Still extends Out {
        final List<Entity> held = new ArrayList<>();
        Still(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            held.removeIf(e -> !e.isAlive() || e.level() != level);
            boolean off = !p.onGround() && !p.isInWater() || KineticTravel.floats(p);
            if (!off) { for (Entity e : held) { TelekinesisService.floats(e, false); TelekinesisService.setVelocity(e, new Vec3(0, -.1, 0)); } held.clear(); return false; }
            for (Projectile shot : Shots.near(p, Casts.centre(p), STILL_AIR_RADIUS + 3)) {
                if (held.size() >= STILL_AIR_CAUGHT) break;
                if (Caught.has(shot) || !stops(p, shot) || Shots.meets(shot, Casts.centre(p), STILL_AIR_RADIUS) == null) continue;
                held.add(shot);
                show(p, Piece.KINETIC_SHOT, shot.position(), shot.position().add(shot.getDeltaMovement()), 1, shot);
                sound(p, shot.position(), SoundEvents.AMETHYST_BLOCK_HIT, .5F, 1.4F);
            }
            for (int i = 0; i < held.size(); i++) {
                Entity e = held.get(i);
                double a = i * Math.PI * 2 / STILL_AIR_CAUGHT + age * .05;
                Vec3 to = p.position().add(Math.cos(a) * 1.6, 1.1 + .2 * Math.sin(age * .05 + i), Math.sin(a) * 1.6);
                TelekinesisService.floats(e, true);
                e.setPos(e.position().lerp(to, .35));
                TelekinesisService.setVelocity(e, Vec3.ZERO);
                if (age % 10 == 0) show(p, Piece.KINETIC_SHOT, e.position(), e.position().add(0, 1, 0), 1, e);
            }
            return true;
        }
        @Override protected void end() { for (Entity e : held) if (e.isAlive()) { TelekinesisService.floats(e, false); TelekinesisService.setVelocity(e, new Vec3(0, -.1, 0)); } held.clear(); }
    }
    static void stillAir(ServerPlayer p) {
        if (p.onGround() || p.isInWater() || p.getAbilities().flying && !KineticTravel.floats(p) || !KineticSkills.has(p, KineticSkills.STILL_AIR) || Casts.running(p, Still.class) != null) return;
        go(new Still(p));
    }
}

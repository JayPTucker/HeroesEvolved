package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.shade.ShadeService.Move;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.shade.ShadeGeometry.*;
import static com.jayptucker.heroesevolved.shade.ShadeService.*;

/**
 * Hand Shadows: make a shape with your arms, and your shadow makes the rest of it. The Crocodile bites (held, it grows
 * first), the Stag runs on ahead and tosses, the Owl carries you in one glide, the Tortoise closes over whoever crouches
 * beside you, the Heron stabs once. Each is one gesture and one beat; none of them stays. They are bigger the nearer you
 * stand to a lamp, as on any wall.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class HandShadows {
    private HandShadows() {}

    static boolean press(ServerPlayer p, Press how) {
        ShadeNodes.puppets(p);
        switch (how) {
            case AIR -> { if (Casts.running(p, Owl.class) != null) return false; Casts.start(new Owl(p)); return true; }
            case SPRINT -> { Casts.start(new Stag(p)); return true; }
            case SNEAK -> { if (Casts.running(p, Tortoise.class) != null) return false; Casts.start(new Tortoise(p)); return true; }
            case DODGE -> { return heron(p); }
            default -> {}
        }
        if (Casts.running(p, Crocodile.class) != null) return false;
        LivingEntity foe = aimed(p, DARK * .6);
        if (foe != null) {
            Shadows.Way way = reach(p, foe);
            if (way == null) { short_(p, Shadows.fall(foe).foot()); return false; }
            Casts.start(new Crocodile(p, foe, way));
        } else Casts.start(new Crocodile(p, null, Shadows.toward(p, aimedGround(p, 7), level(p), stretch(p), weight(p), 9)));
        return true;
    }

    /** The Owl folds its wings when the key is pressed again. */
    static boolean again(ServerPlayer p) { return Casts.stop(p, Owl.class); }

    /** How big their light makes it, here and now. */
    static double size(ServerPlayer p) {
        Shadows.Light light = Shadows.fall(p).light();
        boolean lamp = light.lamp() != null;
        return handSize(lamp ? light.lamp().distanceTo(p.position()) : 0, lamp, has(p, "larger_than_life")) * (Umbra.UMBRA.surging(p) ? 1.4 : 1);
    }
    private static double bare(ServerPlayer p, Umbra.Away shadow) { return shadow == null && !Umbra.UMBRA.surging(p) ? Umbra.BARE : 1; }
    private static boolean both(ServerPlayer p) { return has(p, "both_hands"); }

    // ---- The Crocodile

    static final class Crocodile extends Casts.Cast {
        private final LivingEntity foe;
        private final Umbra.Away shadow;
        private final double size;
        private Vec3 at, facing;
        private int bites = -1;

        Crocodile(ServerPlayer p, LivingEntity foe, Shadows.Way way) {
            super(p, NewPowers.SHADE);
            this.foe = foe;
            at = foe == null ? way.end() : Shadows.fall(foe).foot();
            shadow = Umbra.UMBRA.take(p, at);
            size = size(p);
            facing = at.subtract(p.position()).multiply(1, 0, 1);
            facing = facing.lengthSqr() < .01 ? StyleHits.level(p) : facing.normalize();
            flag(p, JAWS, true);
            pose(p, ArmPose.SHADE_JAWS, 80);
            show(p, Piece.SHADE_CROC, at, at.add(facing), size, p, 0);
            if (both(p)) show(p, Piece.SHADE_CROC, at, at.subtract(facing), size, p, 1);
            sound(p, at, SoundEvents.WOOL_BREAK, 1, .4F);
        }
        @Override protected boolean tick() {
            if (bites < 0) {
                boolean held = Press.held(p, Move.HAND_SHADOWS.key);
                if (held && age < CROC_UP + CROC_GROWS || age < CROC_UP) {
                    if (held && age > Press.HOLD) com.jayptucker.heroesevolved.energy.OverexertionService.drain(p, .1);
                    // Until it bites it goes with whoever it is under, a little slower than they do.
                    if (foe != null && foe.isAlive() && foe.level() == level) { Vec3 to = Shadows.fall(foe).foot().subtract(at); at = at.add(to.length() < .16 ? to : to.normalize().scale(.16)); }
                    return true;
                }
                bites = age + CROC_BITE - CROC_UP;
                pose(p, ArmPose.SHADE_JAWS_SHUT, 14);
                show(p, Piece.SHADE_BITE, at, at.add(facing), size * grown(age), p, 0);
                if (both(p)) show(p, Piece.SHADE_BITE, at, at.subtract(facing), size * grown(age), p, 1);
                return true;
            }
            if (age < bites) return true;
            double big = size * grown(age - (CROC_BITE - CROC_UP));
            sound(p, at, SoundEvents.EVOKER_FANGS_ATTACK, 1.2F, (float) (1 / Math.sqrt(big)));
            shake(p, at, 10 + big * 2, (float) (.15 + big * .08), 6);
            for (LivingEntity t : StyleHits.foes(p, at.add(0, big * .5, 0), CROC_LONG * big * .62)) {
                Vec3 d = t.position().subtract(at);
                if (Math.abs(d.dot(facing)) > CROC_LONG * big * .56 || Math.abs(d.dot(StyleHits.right(facing))) > .75 * big + t.getBbWidth() * .5 || t.getY() > at.y + 1.6 * big) continue;
                blow(p, t, damage(p, 7.5) * bare(p, shadow) * (1 + (grown(age) - 1) * .35) * (both(p) ? 1.5 : 1), at.subtract(facing.scale(2)));
                Casts.move(t, new Vec3(0, .18, 0));
                Captives.hold(p, t, Captives.How.ROOTED, 16);
            }
            return false;
        }
        @Override protected void end() { flag(p, JAWS, false); Umbra.UMBRA.done(p, shadow, at); }
    }
    /** How much it has grown with the arms kept open. */
    public static double grown(double age) { return 1 + 2 * Math.clamp((age - Press.HOLD) / (CROC_UP + CROC_GROWS - Press.HOLD), 0, 1); }

    // ---- The Stag

    private static final class Stag extends Casts.Cast {
        private final Umbra.Away shadow;
        private final Shadows.Way way;
        private final Vec3 look;
        private final double size;
        private final Set<UUID> tossed = new HashSet<>();
        Stag(ServerPlayer p) {
            super(p, NewPowers.SHADE);
            shadow = Umbra.UMBRA.take(p, p.position());
            look = StyleHits.level(p); size = size(p);
            way = Shadows.toward(p, p.position().add(look.scale(STAG_TICKS * STAG_SPEED)), ShadeService.level(p), stretch(p), weight(p), STAG_TICKS * STAG_SPEED + 4);
            pose(p, ArmPose.SHADE_ANTLERS, 22);
            // One each side of them with both hands, or the one in front.
            for (int side : both(p) ? new int[]{-1, 1} : new int[]{0}) {
                Vec3 off = StyleHits.right(look).scale(side * 1.4 * size);
                show(p, Piece.SHADE_STAG, p.position().add(off), way.end().add(off), size, p);
            }
            sound(p, p.position(), SoundEvents.HORSE_GALLOP, .8F, .7F);
        }
        @Override protected boolean tick() {
            double far = age * STAG_SPEED;
            if (age > STAG_TICKS || far > way.total() + .5) return false;
            Vec3 at = way.at(far / Math.max(1, way.total()));
            for (LivingEntity t : StyleHits.foes(p, at.add(0, .6, 0), (both(p) ? 2.6 : 1.5) * size)) if (tossed.add(t.getUUID())) {
                blow(p, t, damage(p, 5) * bare(p, shadow), at);
                Casts.hurl(p, t, look.scale(.55).add(0, .62, 0), damage(p, 2));
                sound(p, t.position(), SoundEvents.GOAT_RAM_IMPACT, .9F, .8F);
            }
            if (age % 6 == 0) sound(p, at, SoundEvents.HORSE_GALLOP, .4F, .7F);
            return true;
        }
        @Override protected void end() { Umbra.UMBRA.done(p, shadow, way.end()); }
    }

    // ---- The Owl

    /** One long glide with no sound to it at all: their own client flies it while the flag is up ({@code client/ClientShade}). */
    static final class Owl extends Casts.Cast {
        private final Umbra.Away shadow;
        Owl(ServerPlayer p) {
            super(p, NewPowers.SHADE);
            shadow = Umbra.UMBRA.take(p, p.position());
            flag(p, GLIDING, true);
            pose(p, ArmPose.SHADE_OWL, OWL_TICKS);
            StyleMotion.push(p, p.getLookAngle().multiply(1, .3, 1).normalize().scale(OWL_SPEED).add(0, .22, 0));
        }
        private int most() { return both(p) ? OWL_TICKS * 2 : OWL_TICKS; }
        @Override protected boolean tick() {
            p.resetFallDistance();
            StyleMotion.cushion(p, 10);
            if (age % 90 == 0) pose(p, ArmPose.SHADE_OWL, OWL_TICKS);
            return age < most() && !(age > 4 && (p.onGround() || p.isInWater() || p.horizontalCollision && age > 10));
        }
        @Override protected void end() {
            flag(p, GLIDING, false);
            StyleMotion.cushion(p, 60);
            pose(p, ArmPose.SHADE_LET_GO, 10);
            Umbra.UMBRA.done(p, shadow, p.position());
        }
    }

    // ---- The Tortoise

    static final class Tortoise extends Casts.Cast {
        private final Umbra.Away shadow;
        final Vec3 at;
        final double radius;
        Tortoise(ServerPlayer p) {
            super(p, NewPowers.SHADE);
            at = p.position();
            shadow = Umbra.UMBRA.take(p, at);
            radius = ShadeGeometry.SHELL * Math.min(2.2, size(p)) * (both(p) ? 1.35 : 1);
            pose(p, ArmPose.SHADE_CURL, SHELL_TICKS);
            flag(p, SHELL_BIT, true);
            show(p, Piece.SHADE_SHELL, at, at.add(0, 1, 0), radius, null);
            stands(Piece.SHADE_SHELL, at, SHELL_TICKS + 14);
            sound(p, at, SoundEvents.TURTLE_EGG_HATCH, 1, .4F);
        }
        boolean inside(Entity e) { return e != null && e.level() == level && e.position().distanceToSqr(at) < (radius + .3) * (radius + .3); }
        boolean shut() { return age >= SHELL_SHUTS; }
        @Override protected boolean tick() {
            if (shut()) for (Projectile shot : Shots.near(p, at.add(0, .8, 0), radius + 5)) {
                Vec3 hit = Shots.meets(shot, at, radius);
                if (hit == null) continue;
                shot.setDeltaMovement(shot.getDeltaMovement().scale(-.25));
                shot.hurtMarked = true;
                answer(p, hit, hit.subtract(at), .8);
                sound(p, hit, SoundEvents.SHIELD_BLOCK, .7F, .6F);
            }
            return age < SHELL_TICKS && inside(p);
        }
        @Override protected void end() { flag(p, SHELL_BIT, false); Umbra.UMBRA.done(p, shadow, at); }
    }
    private static final int SHELL_BIT = ShadeService.SHELL;

    /** Nothing from outside a closed shell reaches whoever is in it. */
    @SubscribeEvent
    public static void shelled(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide || event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        for (Tortoise shell : Casts.all(Tortoise.class)) {
            if (!shell.shut() || !shell.inside(event.getEntity()) || event.getEntity() != shell.p && !Allies.allied(shell.p, event.getEntity())) continue;
            Entity by = event.getSource().getDirectEntity();
            if (by != null && shell.inside(by) && !(by instanceof Projectile)) continue;
            if (by == null && event.getSource().getSourcePosition() == null) continue;
            event.setCanceled(true);
            Vec3 from = by == null ? event.getSource().getSourcePosition() : by.position();
            Vec3 out = from.subtract(shell.at).normalize();
            answer(shell.p, shell.at.add(out.scale(shell.radius)).add(0, .8, 0), out, 1);
            return;
        }
    }

    // ---- The Heron

    private static boolean heron(ServerPlayer p) {
        LivingEntity foe = Press.evaded(p);
        if (foe == null) foe = aimed(p, 8);
        double size = Math.min(2.2, size(p));
        Vec3 from = p.position(), dir = foe == null ? StyleHits.level(p) : foe.position().subtract(from).multiply(1, 0, 1).normalize();
        Umbra.Away shadow = Umbra.UMBRA.take(p, from);
        double bare = bare(p, shadow);
        pose(p, ArmPose.SHADE_HERON, 18);
        show(p, Piece.SHADE_HERON, from, from.add(dir), size, p, 0);
        if (both(p)) show(p, Piece.SHADE_HERON, from, from.add(dir), size, p, 1);
        LivingEntity target = foe;
        for (int n = 0; n < (both(p) ? 2 : 1); n++) {
            int which = n;
            Casts.start(later(p, HERON_IN + n * 6, () -> {
                Vec3 tip = from.add(dir.scale(HERON_LONG * size));
                LivingEntity t = target != null && target.isAlive() && new Shadows.Fall(from, tip, Shadows.fall(p).light(), true).off(target.position()) < 1.2 ? target
                        : StyleHits.firstInTube(p, from.add(0, .8, 0), dir, HERON_LONG * size, .8, false);
                sound(p, tip, SoundEvents.TRIDENT_HIT, .9F, 1.5F);
                if (t != null) {
                    blow(p, t, damage(p, 8) * bare, from);
                    Casts.move(t, dir.scale(.7).add(0, .15, 0));
                    show(p, Piece.SHADE_TOUCH, Casts.centre(t), Casts.centre(t).subtract(dir), 1.4, null);
                }
                if (which == 0) Umbra.UMBRA.done(p, shadow, tip);
            }));
        }
        return true;
    }

    /** Where a Hand Shadow would fall on a wall near {@code p}: a fire on one side of them and a wall on the other. */
    static boolean onAWall(ServerPlayer p) {
        Shadows.Light light = Shadows.fall(p).light();
        if (light.lamp() == null || light.lamp().distanceTo(p.position()) > 6) return false;
        Vec3 way = light.away(p.position()), eye = p.position().add(0, 1.2, 0);
        for (double d = 1; d <= 9; d += .5) {
            BlockPos pos = BlockPos.containing(eye.add(way.scale(d)));
            if (p.level().getBlockState(pos).isCollisionShapeFullBlock(p.level(), pos)) return p.level().getBlockState(pos.above()).isCollisionShapeFullBlock(p.level(), pos.above());
        }
        return false;
    }
    static List<LivingEntity> audience(ServerPlayer p, double radius) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radius), t -> t != p && t.isAlive() && t.hasLineOfSight(p));
    }
}

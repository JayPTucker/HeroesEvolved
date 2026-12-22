package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.entropy.EntropyService.Move;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.entropy.EntropyGeometry.*;
import static com.jayptucker.heroesevolved.entropy.EntropyService.*;

/** Bare Hand: a palm put up as the blow comes, and what comes is old when it gets there. It stops things, never light. */
final class BareHand {
    private BareHand() {}

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case TAP -> { pose(p, ArmPose.ENT_CATCH, CATCH + 4); Casts.start(new Catch(p, false, false)); }
            case SNEAK -> {
                LivingEntity friend = friend(p);
                pose(p, friend == null ? ArmPose.ENT_CATCH : ArmPose.ENT_STAND_IN, CATCH + 8);
                // Beside them already by the time it lands.
                if (friend != null) StyleMotion.dash(p, beside(p, friend).scale(1 / 4.0), 0, 4, 6, false, false);
                Casts.start(new Catch(p, false, friend != null));
            }
            case SPRINT -> { pose(p, ArmPose.ENT_SNATCH, CATCH + 6); Casts.start(new Catch(p, true, false)); StyleMotion.dash(p, StyleHits.level(p).scale(.62), 0, 6, 8, false, false); }
            case AIR -> { pose(p, ArmPose.ENT_SOFTEN, 30); Casts.start(new Soften(p)); }
            case DODGE -> { return arm(p); }
        }
        sound(p, p.position(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), .7F, .8F);
        return true;
    }

    private static LivingEntity friend(ServerPlayer p) {
        LivingEntity best = null; double least = 5 * 5;
        for (LivingEntity t : Casts.friends(p, p.position(), 5, false)) if (t.distanceToSqr(p) < least) { least = t.distanceToSqr(p); best = t; }
        return best;
    }
    private static Vec3 beside(ServerPlayer p, LivingEntity friend) {
        LivingEntity threat = null; double least = 100;
        for (LivingEntity t : StyleHits.foes(p, friend.position(), 9)) if (t.distanceToSqr(friend) < least) { least = t.distanceToSqr(friend); threat = t; }
        Vec3 out = threat == null ? p.getLookAngle() : threat.position().subtract(friend.position());
        Vec3 to = friend.position().add(out.multiply(1, 0, 1).normalize().scale(1.1)).subtract(p.position()).multiply(1, 0, 1);
        return to.length() > 4 ? to.normalize().scale(4) : to;
    }

    /** Whether a blow is a thing (a blade, a claw, an arrow, a shell) and not fire, light, sound or magic. */
    static boolean thing(DamageSource harm) {
        return harm.getDirectEntity() != null && harm.getSourcePosition() != null && !harm.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !harm.is(DamageTypeTags.BYPASSES_SHIELD)
                && !harm.is(DamageTypeTags.IS_FIRE) && !harm.is(DamageTypeTags.IS_LIGHTNING) && !harm.is(net.minecraft.world.damagesource.DamageTypes.SONIC_BOOM) && !harm.is(Places.GAVE_WAY);
    }

    /** The palm is up: the next blow is caught in it. Held past the plan with nothing in it, both go up ({@link Palms}). */
    static final class Catch extends Casts.Cast {
        final boolean running, guard; boolean caught;
        Catch(ServerPlayer p, boolean running, boolean guard) { super(p, NewPowers.ENTROPY); this.running = running; this.guard = guard; }
        @Override protected boolean tick() {
            if (caught) return false;
            for (Projectile shot : Shots.near(p, p.getEyePosition(), 3.4)) if (Shots.meets(shot, Casts.centre(p), 1.1) != null || guard && Shots.meets(shot, Casts.centre(p), 3) != null) {
                rot(p, shot);
                if (!caught) { caught = true; Grey.GREY.home(p, shot.position(), 1); }
            }
            if (age == Press.HOLD && !running && !guard && !caught && Press.held(p, Move.HAND.key)) { Casts.start(new Palms(p)); return false; }
            return age < CATCH + (guard ? 6 : 0);
        }
    }

    /** Both palms up: whatever is thrown or shot gets to you old, and drops at your feet. */
    static final class Palms extends Casts.Cast {
        Palms(ServerPlayer p) { super(p, NewPowers.ENTROPY); flag(p, PALMS, true); }
        @Override protected boolean tick() {
            if (age % 10 == 1) pose(p, ArmPose.ENT_SHIELD, 14);
            boolean never = has(p, "never_arrives");
            double reach = never ? 8 : 3;
            for (Projectile shot : Shots.near(p, p.getEyePosition(), reach + 3)) {
                Vec3 to = shot.position().subtract(p.getEyePosition());
                if (!never && to.normalize().dot(p.getLookAngle()) < .2) continue;
                if (Shots.meets(shot, p.getEyePosition(), reach) != null || to.length() < reach) rot(p, shot);
            }
            return Press.held(p, Move.HAND.key) && age < PALMS_MOST && OverexertionService.drain(p, never ? .45 : .3);
        }
        @Override protected void end() { flag(p, PALMS, false); }
    }

    /** A shot goes old in the air and falls to bits. A bomb coughs. */
    static void rot(ServerPlayer p, Projectile shot) {
        Vec3 at = shot.position();
        show(p, Piece.ENT_DUD, at, at.add(shot.getDeltaMovement().normalize()), shot.getBbWidth() > .6 ? 1.6 : 1, null, shot.getId());
        sound(p, at, SoundEvents.GRAVEL_BREAK, .8F, 1.3F);
        shot.discard();
    }

    /** Hands down as you fall: the ground goes to powder and takes the landing. */
    static final class Soften extends Casts.Cast {
        Soften(ServerPlayer p) { super(p, NewPowers.ENTROPY); }
        @Override protected boolean tick() {
            StyleMotion.cushion(p, 12);
            if (!p.onGround() && !p.isInWater()) return age < 200;
            Vec3 at = p.position();
            powder(p, at);
            pose(p, ArmPose.ENT_PALM_DOWN, 10);
            if (has(p, "powder_fall")) for (LivingEntity t : StyleHits.foes(p, at, 4)) if (t.onGround()) { Places.print(p, t, Place.LEGS, Places.How.QUIET); Captives.hold(p, t, Captives.How.HELD, 16); show(p, Piece.ENT_SLIP, t.position(), t.position().add(t.getLookAngle()), t.getBbHeight(), t); }
            return false;
        }
    }
    static void powder(ServerPlayer p, Vec3 at) {
        Map<BlockPos, Integer> cells = new HashMap<>();
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) if (x * x + z * z < 6) {
            BlockPos top = surface(p.serverLevel(), (int) Math.floor(at.x) + x, at.y, (int) Math.floor(at.z) + z, 1, 2);
            if (top != null) cells.put(top, (int) Math.sqrt(x * x + z * z) * 2);
        }
        Surfaces.lay(p, at, cells, 100);
        show(p, Piece.ENT_POWDER, at, at.add(0, 1, 0), 1.6, null);
        sound(p, at, SoundEvents.SAND_FALL, 1.2F, .7F);
        sound(p, at, SoundEvents.POWDER_SNOW_FALL, 1, .7F);
    }

    /** Right after a dodge: the arm, instead of the blade. It stays old. */
    private static boolean arm(ServerPlayer p) {
        LivingEntity foe = Press.evaded(p);
        if (foe == null) { EntropyService.Look at = look(p, REACH + .5); foe = at == null ? null : at.body(); }
        if (foe == null || foe.distanceTo(p) > 6 || !Places.ages(p, foe)) { pose(p, ArmPose.ENT_CATCH, CATCH + 4); Casts.start(new Catch(p, false, false)); return true; }
        LivingEntity t = foe;
        pose(p, ArmPose.ENT_CAUGHT, 16);
        later(p, 3, () -> {
            if (!t.isAlive()) return;
            Places.ripen(p, t, Place.HOLDS);
            Places.linger(t, STAYS);
            Vec3 at = Casts.centre(t).add(p.getEyePosition().subtract(Casts.centre(t)).normalize().scale(t.getBbWidth() * .6));
            show(p, Piece.ENT_PRINT, at, p.getEyePosition(), 1, t);
            sound(p, at, SoundEvents.ARMOR_EQUIP_CHAIN.value(), 1, .6F);
            if (has(p, "shake_hands")) Casts.start(new Shake(p, t));
        });
        return true;
    }

    /** Shake Hands: you don't let go, and the edge runs up its arm until it pulls free. */
    static final class Shake extends Casts.Cast {
        private final LivingEntity foe;
        Shake(ServerPlayer p, LivingEntity foe) { super(p, NewPowers.ENTROPY); this.foe = foe; }
        @Override protected boolean tick() {
            if (!foe.isAlive() || foe.distanceTo(p) > 4.5 + foe.getBbWidth()) return false;
            if (age % 10 == 1) { pose(p, ArmPose.ENT_SHAKE, 14); if (!Casts.boss(foe)) Captives.hold(p, foe, Captives.How.HELD, 12); }
            Places.keep(foe);
            return age < SHAKE;
        }
    }

    // ---- What came

    /**
     * A blow on {@code victim}: caught, if somebody's palm is there for it. What is left of it goes through (a heavy one is
     * caught at half: they slide back, and it goes away with a print on it).
     */
    static void blow(LivingIncomingDamageEvent event, LivingEntity victim) {
        DamageSource harm = event.getSource();
        if (event.getAmount() <= 0 || !thing(harm)) return;
        ServerPlayer hand = null; Catch with = null;
        for (Catch c : Casts.all(Catch.class)) {
            if (c.caught || c.p != victim && !(c.guard && c.p.distanceToSqr(victim) < 25 && com.jayptucker.heroesevolved.team.Allies.allied(c.p, victim))) continue;
            hand = c.p; with = c; break;
        }
        if (hand == null && victim instanceof ServerPlayer p && NewPowers.wields(p, NewPowers.ENTROPY)) {
            Palms palms = Casts.running(p, Palms.class);
            if (palms != null && harm.getDirectEntity() instanceof Projectile shot) { rot(p, shot); event.setCanceled(true); return; }
            // Old Hand: one they never saw.
            if (EntropyNodes.oldHand(p, harm)) { hand = p; with = null; }
            // Gone Grey: a blade that lands is the one that breaks.
            else if (Grey.GREY.surging(p) && harm.getDirectEntity() instanceof LivingEntity t && t == harm.getEntity()) {
                event.setAmount(event.getAmount() * .5F);
                after(p, 1, () -> { Places.ripen(p, t, Place.HOLDS); Places.breaks(p, t, Place.HOLDS.bit(), 1); });
                return;
            }
        }
        if (hand == null) return;
        ServerPlayer p = hand;
        if (with != null) with.caught = true;
        if (harm.getDirectEntity() instanceof Projectile shot) { rot(p, shot); event.setCanceled(true); Grey.GREY.home(p, p.getEyePosition(), 1); return; }
        if (!(harm.getDirectEntity() instanceof LivingEntity t)) { event.setCanceled(true); return; }
        boolean heavy = Casts.boss(t) || t instanceof net.minecraft.world.entity.monster.Ravager || event.getAmount() >= 14;
        Vec3 c = Casts.centre(p).add(Casts.centre(t).subtract(Casts.centre(p)).normalize().scale(.7)).add(0, .35, 0);
        show(p, Piece.ENT_CATCH, c, Casts.centre(t), heavy ? 1.5 : 1, p, Stuff.at(t, Place.HOLDS).ordinal());
        sound(p, c, SoundEvents.SHIELD_BLOCK, .7F, .6F);
        Grey.GREY.home(p, c, 1);
        pose(p, with != null && with.running ? ArmPose.ENT_SNATCH : ArmPose.ENT_CAUGHT, 12);
        com.jayptucker.heroesevolved.progression.EvolutionTrials.advance(p, NewPowers.ENTROPY);
        if (heavy) {
            event.setAmount(event.getAmount() * .5F);
            StyleMotion.skid(p, p.position().subtract(t.position()).multiply(1, 0, 1).normalize().scale(.7), 8);
            after(p, 1, () -> Places.print(p, t, Place.HOLDS, Places.How.TOUCH));
            shake(p, p.position(), 8, .3F, 8);
            return;
        }
        event.setCanceled(true);
        boolean taken = with != null && with.running;
        after(p, 1, () -> { if (!t.isAlive()) return; Places.ripen(p, t, Place.HOLDS); });
        if (has(p, "shake_hands") && !taken) after(p, 2, () -> { if (t.isAlive()) Casts.start(new Shake(p, t)); });
        else after(p, 4, () -> {
            if (!t.isAlive()) return;
            var look = t.getMainHandItem().copy();
            if (Places.breaks(p, t, Place.HOLDS.bit(), 1) > 0 && taken) Spoils.take(p, look, Stuff.of(look, Stuff.BONE));
        });
    }

    static List<Catch> up() { return Casts.all(Catch.class); }
}

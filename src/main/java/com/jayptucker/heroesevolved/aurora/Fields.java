package com.jayptucker.heroesevolved.aurora;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.List;
import java.util.UUID;

import static com.jayptucker.heroesevolved.aurora.AuroraGeometry.*;
import static com.jayptucker.heroesevolved.aurora.AuroraService.*;

/**
 * Deflection Field: the planet's own shield in small. A shot that meets it slides away over the curtain, which ripples
 * out from where it struck; a blast is let past and loses most of itself. Tapped it is a quick field in front, and
 * tapped just as a shot arrives the shot goes round you into the nearest foe (Bullet Bend); held it is a dome over you
 * and your friends.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Fields {
    public static final double DOME_DRAIN = 5;

    private Fields() {}

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case AIR -> below(p);
            case SPRINT -> { pose(p, ArmPose.AURORA_FIELD, 60); start(new Front(p, 60, true)); }
            case SNEAK -> {
                LivingEntity friend = friend(p, 24);
                if (friend == null) { say(p, "aurora.heroesevolved.no_friend"); return false; }
                pose(p, ArmPose.AURORA_PUSH, 14);
                show(p, Piece.AURORA_PULL, hand(p), Casts.centre(friend), 1, p, friend.getId());
                Casts.start(new Dome(p, friend, 140));
            }
            case DODGE -> { pose(p, ArmPose.AURORA_DOME, 34); Casts.stop(p, Dome.class); Casts.start(new Dome(p, p, 34)); }
            default -> { pose(p, ArmPose.AURORA_FIELD, FRONT_TICKS); start(new Front(p, FRONT_TICKS, false)); }
        }
        sound(p, p.position(), SoundEvents.CONDUIT_ACTIVATE, .8F, 1.7F);
        return true;
    }

    private static void start(Front front) { Casts.stop(front.p, Front.class); Casts.stop(front.p, Dome.class); Casts.start(front); }

    static LivingEntity friend(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        LivingEntity best = null;
        double score = .8;
        for (LivingEntity t : Casts.friends(p, p.position(), range, false)) {
            double aim = Casts.centre(t).subtract(eye).normalize().dot(look);
            if (aim > score && StyleHits.exposed(p, eye, Casts.centre(t))) { score = aim; best = t; }
        }
        return best;
    }

    /** What happens to a shot the field turns: into the nearest foe, back at the shooter, or only aside. */
    private static void turned(ServerPlayer p, Vec3 centre, Vec3 at) {
        show(p, Piece.AURORA_RIPPLE, at, at.add(at.subtract(centre).normalize()), 1, null);
        sound(p, at, SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.5F);
    }

    private static final class Front extends Casts.Cast {
        private final int ticks;
        private final boolean runs;
        private boolean bent;
        Front(ServerPlayer p, int ticks, boolean runs) { super(p, NewPowers.AURORA); this.ticks = ticks; this.runs = runs; flag(p, FRONT, true); }
        @Override protected boolean tick() {
            // Still down when the plan is done: the field closes round you as a dome.
            if (!runs && age == Press.HOLD && Press.held(p, Move.FIELD.key)) { Casts.start(new Dome(p, p, 0)); return false; }
            Vec3 centre = p.position().add(0, 1, 0), aim = p.getLookAngle();
            for (Projectile shot : Shots.near(p, centre, AuroraGeometry.DOME + 6)) {
                Vec3 at = Shots.meets(shot, centre, AuroraGeometry.DOME * .8);
                if (at == null || at.subtract(centre).normalize().dot(aim) < .2) continue;
                shot.setPos(at);
                // Bullet Bend: tapped just as it arrives, the shot curves round you and into the nearest foe.
                LivingEntity next = age <= PERFECT && !runs ? nearestFoe(p, shot, 32) : null;
                if (next != null) { Techniques.find(p, NewPowers.AURORA, "bullet_bend"); Shots.turn(shot, Casts.centre(next).subtract(at), p); }
                else Shots.turn(shot, back(p, shot, at, centre), has(p, "mirror") ? p : null);
                Shots.counted(p, shot);
                turned(p, centre, at);
                bent = true;
            }
            if (runs) for (LivingEntity foe : StyleHits.foes(p, centre.add(StyleHits.level(p).scale(1.6)), 1.5)) if (age % 6 == 0) {
                Casts.hurt(p, foe, AuroraField.damage(p, 1.5));
                Casts.move(foe, StyleHits.level(p).scale(.9).add(0, .25, 0));
            }
            return age < ticks;
        }
        @Override protected void end() { flag(p, FRONT, false); }
    }

    private static LivingEntity nearestFoe(ServerPlayer p, Projectile shot, double range) {
        return StyleHits.foes(p, p.position(), range).stream().filter(t -> StyleHits.exposed(p, p.getEyePosition(), Casts.centre(t)))
                .min(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
    }

    private static Vec3 back(ServerPlayer p, Projectile shot, Vec3 at, Vec3 centre) {
        Entity shooter = shot.getOwner();
        return has(p, "mirror") && shooter != null && shooter.isAlive() && shooter.level() == p.level()
                ? shooter.getBoundingBox().getCenter().subtract(at) : Shots.slide(shot, at, centre);
    }

    /** The dome, on the wielder or a friend: held (ticks 0) or for a set time. */
    static final class Dome extends Casts.Cast {
        final LivingEntity over;
        private final int ticks;
        private final double radius;
        Dome(ServerPlayer p, LivingEntity over, int ticks) {
            super(p, NewPowers.AURORA);
            this.over = over; this.ticks = ticks; radius = has(p, "haven") ? HAVEN : AuroraGeometry.DOME;
            if (over == p) { flag(p, WIDE, radius > AuroraGeometry.DOME); flag(p, DOME_FLAG, true); if (ticks == 0) pose(p, ArmPose.AURORA_DOME, 1200); }
            else show(p, Piece.AURORA_DOME, over.position(), over.position().add(0, 1, 0), radius, over, ticks);
        }
        private static final int DOME_FLAG = AuroraService.DOME;
        Vec3 centre() { return over.position().add(0, .2, 0); }
        @Override protected boolean tick() {
            if (!over.isAlive() || over.level() != level || ticks > 0 && age >= ticks) return false;
            if (ticks == 0 && !Press.held(p, Move.FIELD.key)) return false;
            if (ticks == 0 && age % 5 == 0 && !OverexertionService.drain(p, DOME_DRAIN / 4 * (has(p, "haven") ? 1.3 : 1))) return false;
            Vec3 centre = centre();
            if (age >= DOME_RISE / 2) for (Projectile shot : Shots.near(p, centre, radius + 6)) {
                Vec3 at = Shots.meets(shot, centre, radius);
                if (at == null) continue;
                shot.setPos(at);
                Shots.turn(shot, back(p, shot, at, centre), has(p, "mirror") ? p : null);
                Shots.counted(p, shot);
                turned(p, centre, at);
            }
            if (age % 20 == 0 && has(p, "haven")) for (LivingEntity f : Casts.friends(p, centre, radius, true))
                if (f instanceof ServerPlayer friend) com.jayptucker.heroesevolved.energy.PlayerEnergyService.restore(friend, 3);
            return true;
        }
        @Override protected void end() { if (over == p) { flag(p, DOME_FLAG, false); flag(p, WIDE, false); if (ticks == 0) ArmPosePayload.clear(p); } }
        boolean covers(Entity e) { return e.position().distanceToSqr(centre()) <= radius * radius; }
    }

    /** In the air: a field beneath that lets you and your friends down softly. */
    private static void below(ServerPlayer p) {
        pose(p, ArmPose.AURORA_HOVER, 24);
        show(p, Piece.AURORA_LEAP, p.position(), p.position().add(0, 1, 0), 2.6, p, 1);
        for (LivingEntity t : Casts.friends(p, p.position(), 10, true)) {
            t.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 120, 0, false, false, true), p);
            t.resetFallDistance();
            if (t.getDeltaMovement().y < -.3) t.setDeltaMovement(t.getDeltaMovement().multiply(1, .2, 1));
            t.hurtMarked = true;
        }
    }

    // ---- Blasts and lightning, for whoever a field covers

    /** Whose field covers {@code e} now, or null. */
    static ServerPlayer covering(Entity e) {
        ServerPlayer by = over(e);
        // A field round one of a Duplicator is round all of them.
        return by != null ? by : com.jayptucker.heroesevolved.duplication.Reactions.field(e, Fields::over);
    }
    /** Whose field {@code e} is standing in, or null. */
    public static ServerPlayer over(Entity e) {
        for (Dome d : Casts.all(Dome.class)) if (d.covers(e) && !(e instanceof LivingEntity t && Casts.foe(d.p, t))) return d.p;
        for (AuroraUltimates.Magnetosphere m : AuroraUltimates.domes()) if (m.covers(e) && !(e instanceof LivingEntity t && Casts.foe(m.player, t))) return m.player;
        return null;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void incoming(LivingIncomingDamageEvent event) {
        LivingEntity t = event.getEntity();
        if (t.level().isClientSide) return;
        var source = event.getSource();
        // Polar Glow: whoever is lit takes more from the wielder's party.
        UUID lit = AuroraField.litBy(t);
        if (lit != null && source.getEntity() instanceof LivingEntity attacker && t.level().getPlayerByUUID(lit) instanceof ServerPlayer owner
                && (attacker == owner || com.jayptucker.heroesevolved.team.Allies.allied(owner, attacker))) event.setAmount(event.getAmount() * 1.15F);
        boolean blast = source.is(DamageTypeTags.IS_EXPLOSION), bolt = source.is(DamageTypeTags.IS_LIGHTNING), shot = source.is(DamageTypeTags.IS_PROJECTILE);
        if (!blast && !bolt && !shot) return;
        ServerPlayer owner = covering(t);
        if (owner == null) return;
        // A shot that is already this close (a gun's, faster than a tick) still meets the field.
        double left = shot ? .15 : bolt ? .5 : .4;
        if ((blast || bolt) && has(owner, "grounding")) {
            left *= .4;
            show(owner, Piece.AURORA_GROUND, t.position().add(0, 2.4, 0), t.position(), 1.2, null);
        }
        event.setAmount((float) (event.getAmount() * left));
        Vec3 from = source.getSourcePosition();
        Vec3 out = from == null ? new Vec3(0, 1, 0) : from.subtract(t.position()).normalize(), at = t.position().add(0, 1, 0).add(out.scale(AuroraGeometry.DOME * .9));
        show(owner, Piece.AURORA_RIPPLE, at, at.add(out), blast ? 2.2 : 1, null);
    }

    static List<Dome> domes() { return Casts.all(Dome.class); }
}

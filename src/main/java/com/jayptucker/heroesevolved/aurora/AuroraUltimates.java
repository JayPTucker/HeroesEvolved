package com.jayptucker.heroesevolved.aurora;

import com.jayptucker.heroesevolved.regeneration.BodyService;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.aurora.AuroraGeometry.*;

/** Aurora's three Supers: Iron Tide (Offense), Magnetosphere (Defense) and Northern Lights (Support). */
public final class AuroraUltimates {
    public static final Ultimates.Ultimate OFFENSE = Ultimates.Ultimate.offense(IronTide::new, TIDE_LENGTH);
    public static final Ultimates.Ultimate DEFENSE = Ultimates.Ultimate.defense((p, tier, foe) -> new Magnetosphere(p, tier));
    public static final Ultimates.Ultimate SUPPORT = Ultimates.Ultimate.support((p, tier, foe) -> new NorthernLights(p, tier));

    private static final List<Magnetosphere> DOMES = new ArrayList<>();
    static List<Magnetosphere> domes() { DOMES.removeIf(m -> m.gone); return DOMES; }

    private AuroraUltimates() {}

    /**
     * Iron Tide: every iron thing within thirty blocks rises behind you into a wave and goes over your head and down
     * your aim, taking whoever it meets along. The iron it seems to borrow from the world is only ever drawn: no block
     * leaves its place.
     */
    public static final class IronTide extends Ultimates.Run {
        public static final int TICKS = TIDE_CRASHES + 24;
        private final Map<UUID, Integer> taken = new HashMap<>();
        private final java.util.Set<UUID> crushed = new java.util.HashSet<>();
        IronTide(ServerPlayer p, int tier, LivingEntity foe) { super(p, tier, "aurora", "aurora_iron_tide", foe); }
        @Override protected int length() { return TICKS; }
        /** How far down the aim the crest is at {@code age} (from behind the caster to {@code TIDE_LENGTH}). */
        public static double crest(double age) {
            double k = Math.clamp((age - TIDE_RISES) / (double) (TIDE_CRASHES - TIDE_RISES), 0, 1);
            return -5 + (TIDE_LENGTH + 5) * k * k * (1.6 - .6 * k);
        }
        @Override protected void open() {
            release();
            cue();
            pose(ArmPose.AURORA_CALL, TIDE_RISES);
            piece(Piece.AURORA_ULT_TIDE, origin, at(TIDE_LENGTH, 0, 0), (float) TIDE_WIDTH);
            sound(origin, SoundEvents.CHAIN_FALL, 1.5F, .5F);
            cinema(cam().key(0, -4, 2.4, 2.2, 3, 0, 1.5).key(TIDE_RISES, -7, 4.5, 3.6, 5, 0, 3).key(TIDE_CRASHES, -3, 6, 4.2, 14, 0, 1).until(TIDE_CRASHES + 6));
        }
        @Override protected void beat(int age) {
            if (age < TIDE_RISES) {
                for (Entity e : level.getEntities(player, new AABB(origin, origin).inflate(30, 10, 30), Iron::loose)) { e.setDeltaMovement(at(-3, 0, 5).subtract(e.position()).scale(.08)); e.hurtMarked = true; }
                if (age % 6 == 0) { shake(origin, 24, .1F + age * .008F, 6); sound(origin, SoundEvents.CHAIN_HIT, 1, .5F + age * .01F); }
                return;
            }
            if (age == TIDE_RISES) { pose(ArmPose.AURORA_PUSH, 30); sound(origin, SoundEvents.TRIDENT_RIPTIDE_3.value(), 1.4F, .6F); shake(origin, 30, .5F, 16); }
            if (age <= TIDE_CRASHES) {
                double crest = crest(age), step = crest(age + 1) - crest;
                Vec3 front = at(crest, 0, 1.4);
                for (LivingEntity t : StyleHits.foes(player, front, TIDE_WIDTH + 2)) {
                    Vec3 d = t.position().subtract(origin);
                    if (Math.abs(d.dot(facing) - crest) > 2.6 || Math.abs(d.dot(side)) > TIDE_WIDTH) continue;
                    Integer last = taken.get(t.getUUID());
                    if (last == null) { hit(t, 5 + tier * .5F); Pull.strip(player, t); AuroraField.magnetize(player, t); }
                    else if (age - last >= 8) hit(t, 1.5F);
                    if (last == null || age - last >= 8) taken.put(t.getUUID(), age);
                    // Driven into something that stops them, they never reach the crash: the iron piles onto them there.
                    if (last != null && t.horizontalCollision && crushed.add(t.getUUID())) hit(t, 6 + tier);
                    // What wears iron goes with it; anyone else is rolled along until it leaves them behind.
                    if (!Casts.boss(t)) StyleMotion.push(t, facing.scale(Iron.armoured(t) ? step + .1 : step * .92).add(0, .12, 0));
                }
                for (Projectile shot : Shots.near(player, front, TIDE_WIDTH)) Shots.turn(shot, facing.add(0, .2, 0), player);
                if (age % 8 == 0) { sound(front, SoundEvents.ANVIL_LAND, .7F, .5F); shake(front, 22, .3F, 8); }
            }
            if (age == TIDE_CRASHES) {
                Vec3 end = at(TIDE_LENGTH, 0, 0);
                for (LivingEntity t : StyleHits.foes(player, end.add(0, 1, 0), TIDE_WIDTH + 1)) { if (crushed.add(t.getUUID())) hit(t, 8 + tier); shove(t, end, 1.1, .6); }
                shake(end, 40, .9F, 16);
                sound(end, SoundEvents.GENERIC_EXPLODE.value(), 1.5F, .5F);
                sound(end, SoundEvents.ANVIL_LAND, 1.5F, .4F);
                Lodes.LODES.fill(player);
            }
        }
    }

    /** Magnetosphere: the planet's shield in small. The turning is this same dome over the sky. */
    public static final class Magnetosphere extends Ultimates.Run {
        boolean gone;
        Magnetosphere(ServerPlayer p, int tier) { super(p, tier, "aurora", "aurora_magnetosphere", null); }
        @Override protected int length() { return DOME_TICKS; }
        public Vec3 centre() { return origin; }
        public boolean covers(Entity e) { return !gone && e.level() == level && e.position().distanceToSqr(origin) < MAGNETOSPHERE * MAGNETOSPHERE; }
        @Override protected void open() {
            DOMES.add(this);
            cue();
            pose(ArmPose.AURORA_CALL, 40);
            piece(Piece.AURORA_ULT_DOME, origin, origin.add(0, 1, 0), (float) MAGNETOSPHERE, null, 0);
            sound(origin, SoundEvents.CONDUIT_ACTIVATE, 1.6F, .6F);
            heroShot(44, 3);
        }
        @Override protected void beat(int age) {
            if (age < 8) return;
            for (Projectile shot : Shots.near(player, origin, MAGNETOSPHERE + 6)) {
                Vec3 at = Shots.meets(shot, origin, MAGNETOSPHERE);
                if (at == null) continue;
                shot.setPos(at);
                Shots.turn(shot, Shots.slide(shot, at, origin), null);
                Shots.counted(player, shot);
                piece(Piece.AURORA_RIPPLE, at, at.add(at.subtract(origin).normalize()), 2, null, 0);
                sound(at, SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.3F);
            }
            // Foes caught inside as it rises are pushed out through it; those who walk in later wade.
            for (LivingEntity t : StyleHits.foes(player, origin, MAGNETOSPHERE)) {
                if (age < 20) Casts.move(t, t.position().subtract(origin).multiply(1, 0, 1).normalize().scale(.9).add(0, .1, 0));
                else if (age % 20 == 0) StyleOps.effect(t, MobEffects.MOVEMENT_SLOWDOWN, 30, 1);
            }
            if (everySecond()) sound(origin, SoundEvents.CONDUIT_AMBIENT, 1.2F, 1);
        }
        @Override protected void incoming(LivingIncomingDamageEvent event, LivingEntity victim) {
            if (!covers(victim) || Casts.foe(player, victim)) return;
            if (event.getSource().is(DamageTypeTags.IS_PROJECTILE)) event.setCanceled(true);
            else event.setAmount(event.getAmount() * (event.getSource().is(DamageTypeTags.IS_EXPLOSION) || event.getSource().is(DamageTypeTags.IS_LIGHTNING) ? .15F : .65F));
        }
        @Override protected void tidy(boolean broken) { gone = true; }
    }

    /** Northern Lights: the whole sky answers, and everyone under it is lighter or heavier for it. */
    public static final class NorthernLights extends Ultimates.Run {
        NorthernLights(ServerPlayer p, int tier) { super(p, tier, "aurora", "aurora_northern_lights", null); }
        @Override protected int length() { return LIGHTS_TICKS; }
        private boolean under(Entity e) { return e.level() == level && Math.hypot(e.getX() - origin.x, e.getZ() - origin.z) < LIGHTS_RADIUS; }
        @Override protected void open() {
            cue();
            pose(ArmPose.AURORA_CALL, 50);
            piece(Piece.AURORA_ULT_LIGHTS, origin, origin.add(0, 1, 0), (float) LIGHTS_RADIUS, null, 0);
            sound(origin, SoundEvents.BEACON_POWER_SELECT, 1.6F, .6F);
            heroShot(50, 5);
        }
        @Override protected void beat(int age) {
            if (age % 10 != 0) return;
            for (LivingEntity f : friends(LIGHTS_RADIUS)) {
                StyleOps.effect(f, MobEffects.JUMP, 30, 1);
                StyleOps.effect(f, MobEffects.SLOW_FALLING, 30, 0);
                if (age % 20 == 0) StyleOps.heal(f, 1);
                if (f instanceof ServerPlayer down && down != player && BodyService.isDowned(down)) {
                    BodyService.revive(down);
                    piece(Piece.AURORA_LEAP, down.position(), down.position().add(0, 1, 0), 2, down, 1);
                }
            }
            for (LivingEntity t : StyleHits.foes(player, origin, LIGHTS_RADIUS)) {
                if (!Iron.armoured(t) && !Iron.armed(t)) continue;
                StyleOps.effect(t, MobEffects.MOVEMENT_SLOWDOWN, 30, 2);
                AuroraField.glow(player, t, 60);
                if (!t.onGround()) Casts.move(t, t.getDeltaMovement().multiply(.6, 0, .6).add(0, -.9, 0));
                if (age % 40 == 0) { zap(t, 1 + tier * .3F); Captives.hold(player, t, Captives.How.ROOTED, 16); }
            }
        }
        @Override protected void incoming(LivingIncomingDamageEvent event, LivingEntity victim) {
            // A friend's iron strikes harder under it.
            if (event.getSource().getEntity() instanceof LivingEntity striker && under(striker) && Iron.armed(striker) && !Casts.foe(player, striker)
                    && (striker == player || com.jayptucker.heroesevolved.team.Allies.allied(player, striker))) event.setAmount(event.getAmount() * 1.3F);
        }
    }
}

package com.jayptucker.heroesevolved.sunborn;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.sunborn.SunbornGeometry.*;

/** Sunborn's three Supers: Sunspear (Offense), Aureole (Defense) and Long Day (Support). */
public final class SunbornUltimates {
    public static final Ultimates.Ultimate OFFENSE = Ultimates.Ultimate.offense(Sunspear::new, SPEAR_LENGTH + 6);
    public static final Ultimates.Ultimate DEFENSE = Ultimates.Ultimate.defense((p, tier, foe) -> new Aureole(p, tier));
    public static final Ultimates.Ultimate SUPPORT = Ultimates.Ultimate.support((p, tier, foe) -> new LongDay(p, tier));

    private static final List<LongDay> DAYS = new ArrayList<>();

    private SunbornUltimates() {}

    /** Under a friend's (or their own) Long Day: the sun is up, whatever the clock says. */
    static boolean day(ServerPlayer p) {
        DAYS.removeIf(d -> d.gone);
        for (LongDay d : DAYS) if (d.under(p) && (d.player == p || com.jayptucker.heroesevolved.team.Allies.allied(d.player, p))) return true;
        return false;
    }

    /**
     * Sunspear: a lens wider than a house opens overhead, its ring closes on the mark for two seconds, and a spear of
     * sunlight comes down through it and walks away along the aim.
     */
    public static final class Sunspear extends Ultimates.Run {
        public static final int TICKS = SPEAR_SWEEPS + 16;
        private final Map<UUID, Integer> burnt = new HashMap<>();
        private final Vec3 mark;
        Sunspear(ServerPlayer p, int tier, LivingEntity foe) { super(p, tier, "sunborn", "sunborn_sunspear", foe); mark = foe == null ? origin.add(facing.scale(8)) : foe.position(); }
        @Override protected int length() { return TICKS; }
        /** Where the spear stands {@code age} ticks in, from the mark: along the caster's facing. */
        public static double swept(double age) {
            double k = Math.clamp((age - SPEAR_CLOSES - 8) / (SPEAR_SWEEPS - SPEAR_CLOSES - 8.0), 0, 1);
            return SPEAR_LENGTH * k * k * (3 - 2 * k);
        }
        @Override protected void open() {
            release();
            cue();
            pose(ArmPose.SUN_CALL, SPEAR_CLOSES);
            piece(Piece.SUN_ULT_SPEAR, mark, mark.add(facing), (float) SPEAR_RADIUS);
            sound(mark, SoundEvents.BEACON_ACTIVATE, 1.8F, .6F);
            cinema(cam().key(0, -4, 2.2, 2, 4, 0, 3).key(SPEAR_CLOSES - 4, -6, 4, 3, 8, 0, 5).key(SPEAR_CLOSES + 10, -3, 5, 4, 12, 0, 1).until(SPEAR_CLOSES + 14));
        }
        @Override protected void beat(int age) {
            if (age < SPEAR_CLOSES) {
                if (age % 8 == 0) { sound(mark, SoundEvents.BEACON_AMBIENT, 1.6F, .7F + age * .02F); shake(mark, 26, .06F + age * .004F, 6); }
                return;
            }
            Vec3 at = StyleOps.ground(level, mark.add(facing.scale(swept(age))).add(0, 3, 0));
            if (age == SPEAR_CLOSES) {
                pose(ArmPose.SUN_STEER, SPEAR_SWEEPS - SPEAR_CLOSES);
                sound(at, SoundEvents.TRIDENT_THUNDER.value(), 1.6F, .8F);
                sound(at, SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 1.3F);
                shake(at, 44, .9F, 16);
                for (LivingEntity t : StyleHits.foes(player, at.add(0, 1, 0), SPEAR_RADIUS + 1.5)) { hit(t, 12 + 2 * tier); shove(t, at, .3, .35); burnt.put(t.getUUID(), age); }
                return;
            }
            if (age > SPEAR_SWEEPS) return;
            for (LivingEntity t : StyleHits.foes(player, at.add(0, 1, 0), SPEAR_RADIUS + 1)) {
                if (age - burnt.getOrDefault(t.getUUID(), -100) < 7) continue;
                burnt.put(t.getUUID(), age);
                hit(t, 3 + tier * .4F);
                if (!Casts.boss(t)) Casts.move(t, facing.scale(.4).add(0, .16, 0));
            }
            if (age % 6 == 0) { sound(at, SoundEvents.BEACON_AMBIENT, 2, 1.8F); shake(at, 30, .35F, 7); }
        }
    }

    /** Aureole: a great halo round the party. Blows from outside land dull, shots are drunk, and nobody in it is blinded. */
    public static final class Aureole extends Ultimates.Run {
        Aureole(ServerPlayer p, int tier) { super(p, tier, "sunborn", "sunborn_aureole", null); }
        @Override protected int length() { return AUREOLE_TICKS; }
        private boolean inside(Entity e) { return e != null && e.level() == level && e.position().distanceToSqr(player.position()) < AUREOLE * AUREOLE; }
        @Override protected void open() {
            cue();
            pose(ArmPose.SUN_CALL, 40);
            piece(Piece.SUN_ULT_AUREOLE, origin, origin.add(0, 1, 0), (float) AUREOLE, player, 0);
            sound(origin, SoundEvents.BEACON_ACTIVATE, 1.8F, 1);
            heroShot(44, 3);
        }
        @Override protected void beat(int age) {
            if (age < 8) return;
            for (Projectile shot : Shots.near(player, player.position().add(0, 1, 0), AUREOLE + 5)) {
                Vec3 at = Shots.meets(shot, player.position().add(0, 1, 0), AUREOLE);
                if (at == null) continue;
                shot.discard();
                piece(Piece.SUN_HIT, at, at.add(at.subtract(player.position()).normalize()), 1.4F, null, 0);
                sound(at, SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.6F);
                Daylight.DAYLIGHT.give(player, 3, true);
            }
            if (age % 5 == 0) for (LivingEntity f : friends(AUREOLE)) { f.removeEffect(MobEffects.BLINDNESS); f.removeEffect(MobEffects.DARKNESS); }
            if (everySecond()) sound(player.position(), SoundEvents.BEACON_AMBIENT, 1, 1.4F);
        }
        @Override protected void incoming(LivingIncomingDamageEvent event, LivingEntity victim) {
            if (!inside(victim) || victim != player && !com.jayptucker.heroesevolved.team.Allies.allied(player, victim)) return;
            if (event.getSource().is(DamageTypeTags.IS_PROJECTILE)) event.setCanceled(true);
            else if (event.getSource().getEntity() != null && !inside(event.getSource().getEntity()) || event.getSource().is(DamageTypeTags.IS_EXPLOSION)) event.setAmount(event.getAmount() * .4F);
            else event.setAmount(event.getAmount() * .75F);
        }
    }

    /** Long Day: noon, for forty blocks round, whatever hour it is. */
    public static final class LongDay extends Ultimates.Run {
        boolean gone;
        LongDay(ServerPlayer p, int tier) { super(p, tier, "sunborn", "sunborn_long_day", null); }
        @Override protected int length() { return DAY_TICKS; }
        boolean under(Entity e) { return !gone && e.level() == level && Math.hypot(e.getX() - origin.x, e.getZ() - origin.z) < DAY_RADIUS; }
        @Override protected void open() {
            DAYS.add(this);
            cue();
            pose(ArmPose.SUN_CALL, 46);
            piece(Piece.SUN_ULT_DAY, origin, origin.add(0, 1, 0), (float) DAY_RADIUS, null, 0);
            sound(origin, SoundEvents.BEACON_POWER_SELECT, 1.8F, .8F);
            heroShot(50, 5);
        }
        @Override protected void beat(int age) {
            if (age % 10 != 0) return;
            for (LivingEntity f : friends(DAY_RADIUS)) {
                StyleOps.effect(f, MobEffects.NIGHT_VISION, 230, 0);
                if (f instanceof ServerPlayer friend) PlayerEnergyService.restore(friend, 2);
                if (age % 40 == 0) StyleOps.heal(f, 1);
            }
            for (LivingEntity t : StyleHits.foes(player, origin, DAY_RADIUS)) {
                StyleOps.effect(t, MobEffects.MOVEMENT_SLOWDOWN, 30, 1);
                if (age % 20 == 0 && SunbornService.undead(t)) { zap(t, 1.5F + tier * .3F); SunbornService.show(player, Piece.SUN_SEARED, Casts.centre(t), Casts.centre(t).add(0, 1, 0), t.getBbWidth(), t); }
            }
        }
        @Override protected void tidy(boolean broken) { gone = true; }
    }
}

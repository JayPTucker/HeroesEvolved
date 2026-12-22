package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.*;

/**
 * Old Self, the second signature: the one who never crossed stands in the old land behind the bearer's seams, still with
 * the power the crossing took ({@link OldPower}). For ten seconds they run from seam to seam and strike out through each at
 * whoever is near it. They never leave the old land and nothing here reaches them.
 */
public final class OldSelf extends Signatures.Run {
    public static final String MECHANIC = "old_self";
    private static final double REACH = 9;
    private final int power = OldPower.lost(player);
    private final Map<Integer, Integer> used = new HashMap<>();
    private int next = 12, alone;

    private OldSelf(ServerPlayer p, int tier) { super(p, tier); }

    public static boolean canUse(ServerPlayer p) { return NewPowers.wields(p, NewPowers.WORLDWALKING) && !Walk.walking(p) && !Exile.is(p); }

    public static boolean activate(ServerPlayer p, int tier) {
        OldSelf run = new OldSelf(p, tier);
        if (!Signatures.start(MECHANIC, run)) return false;
        pose(p, ArmPose.WW_SELF, 26);
        if (seams(p).isEmpty()) run.open();
        Seams.Seam first = seams(p).stream().min(Comparator.comparingDouble(s -> s.at().distanceToSqr(p.position()))).orElse(null);
        show(p, Piece.WW_SELF, first == null ? p.getEyePosition() : first.at(), Shards.heart(p), 1, p, run.power + 1);
        sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1.4F, .8F);
        sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4F, .5F);
        return true;
    }

    private static List<Seams.Seam> seams(ServerPlayer p) { return Seams.of(p).stream().filter(s -> !s.flat && !s.still).toList(); }

    /** With none open there is nowhere to strike from: one opens by the bearer, on the side the sword isn't. */
    private void open() {
        Vec3 look = StyleHits.level(player), right = StyleHits.right(look);
        double side = player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? -1 : 1;
        Vec3 at = player.position().add(look.scale(2)).add(right.scale(1.7 * side)).add(0, 1.35, 0);
        Seams.open(player, at, slant(look, 72 * side), 2.7, .8, false, -1, OLD_SELF_TICKS - age + 6);
        sound(player, at, SoundEvents.GLASS_BREAK, .8F, .8F);
    }

    @Override protected boolean tick() {
        List<Seams.Seam> open = seams(player);
        if (open.isEmpty()) { if (++alone >= 20 && age < OLD_SELF_TICKS - 50) { open(); alone = 0; } }
        else alone = 0;
        if (age >= next && age <= OLD_SELF_TICKS - 34) {
            Seams.Seam from = null;
            LivingEntity foe = null;
            // The seam they were at longest ago that has somebody to strike by it.
            for (Seams.Seam s : open) {
                if (!s.open() || from != null && used.getOrDefault(s.id, -1) >= used.getOrDefault(from.id, -1)) continue;
                LivingEntity t = StyleHits.foes(player, s.at(), REACH).stream().filter(f -> StyleHits.exposed(player, s.at(), Casts.centre(f)))
                        .min(Comparator.comparingDouble(f -> f.distanceToSqr(s.at()))).orElse(null);
                if (t != null) { from = s; foe = t; }
            }
            if (from == null) next = age + 4;
            else { used.put(from.id, age); next = age + SELF_EVERY; strikeFrom(from.at(), foe); }
        }
        if (age % 40 == 0) sound(player, player.position(), SoundEvents.WARDEN_HEARTBEAT, .7F, 1);
        return age < OLD_SELF_TICKS;
    }

    private void strikeFrom(Vec3 mouth, LivingEntity foe) {
        show(player, Piece.WW_SELF_HIT, mouth, Casts.centre(foe), 1, foe, seed());
        Casts.start(later(player, SELF_HITS, () -> {
            if (!foe.isAlive() || foe.level() != player.level() || foe.distanceToSqr(mouth) > 14 * 14) return;
            sound(player, mouth, voice(), .9F, 1.1F);
            strike(player, foe, damage(player, 1.8 + tier * .2), mouth);
            does(foe, mouth);
        }));
    }

    /** Whose old self it is, and with what. */
    private int seed() { return player.getId() << 5 | power + 1; }

    private SoundEvent voice() {
        return switch (OldPower.of(power)) {
            case JET -> "hydrokinesis".equals(MimicColors.power(power)) ? SoundEvents.PLAYER_SPLASH_HIGH_SPEED : SoundEvents.FIRECHARGE_USE;
            case LANCES -> SoundEvents.TRIDENT_THROW.value();
            case BOLT -> SoundEvents.TRIDENT_THUNDER.value();
            case RINGS -> SoundEvents.WARDEN_SONIC_BOOM;
            case GRIP -> SoundEvents.BEACON_POWER_SELECT;
            case SLASHES -> SoundEvents.PLAYER_ATTACK_SWEEP;
        };
    }

    /** What each lost power does to whoever it strikes, besides the blow. */
    private void does(LivingEntity t, Vec3 from) {
        String id = power < 0 ? "" : MimicColors.power(power);
        Vec3 away = Casts.centre(t).subtract(from).multiply(1, 0, 1);
        away = away.lengthSqr() < 1e-4 ? StyleHits.level(player) : away.normalize();
        boolean boss = Casts.boss(t);
        switch (id) {
            case "pyrokinesis" -> t.igniteForSeconds(4);
            case "hydrokinesis" -> { t.clearFire(); Casts.move(t, away.scale(1).add(0, .25, 0)); }
            case "radiation" -> StyleOps.effect(t, MobEffects.POISON, 80, 1);
            case "regeneration" -> { player.heal(2); show(player, Piece.WW_WARM, Casts.centre(player), from, 1, player); }
            case "cryokinesis" -> { StyleOps.effect(t, MobEffects.MOVEMENT_SLOWDOWN, 60, 2); t.setTicksFrozen(Math.max(t.getTicksFrozen(), 200)); }
            case "phasing" -> Casts.move(t, away.scale(.3).add(0, .62, 0));
            case "matter_assembly" -> { if (!boss) Captives.hold(player, t, Captives.How.ROOTED, 24); }
            case "electrokinesis" -> {
                LivingEntity near = StyleHits.foes(player, Casts.centre(t), 5).stream().filter(o -> o != t).min(Comparator.comparingDouble(o -> o.distanceToSqr(t))).orElse(null);
                if (near != null) { strike(player, near, damage(player, 1.2), Casts.centre(t)); show(player, Piece.WW_SELF_HIT, Casts.centre(t), Casts.centre(near), .5, near, seed()); }
            }
            case "power_amplification" -> StyleOps.effect(t, MobEffects.WEAKNESS, 80, 0);
            case "quake", "sonic_resonance", "vibe" -> { for (LivingEntity o : StyleHits.foes(player, t.position(), 2.6)) Casts.move(o, o.position().subtract(from).multiply(1, 0, 1).normalize().scale(.7).add(0, .38, 0)); }
            case "flight" -> Casts.move(t, away.scale(1.15).add(0, .5, 0));
            case "invisibility" -> { Casts.move(t, away.scale(.9).add(0, .2, 0)); player.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.ABSORPTION, 100, 0, false, false)); }
            case "telekinesis" -> { if (boss) break; StyleMotion.push(t, new Vec3(0, .78, 0)); Casts.start(later(player, 9, () -> { if (t.isAlive() && !Casts.boss(t)) { StyleMotion.push(t, new Vec3(0, -1.3, 0)); strike(player, t, damage(player, 1.5), Casts.centre(t).add(0, 1, 0)); } })); }
            case "telepathy" -> { if (!boss) Captives.hold(player, t, Captives.How.HELD, 24); }
            case "time_manipulation" -> { StyleOps.effect(t, MobEffects.MOVEMENT_SLOWDOWN, 60, 3); StyleOps.effect(t, MobEffects.WEAKNESS, 60, 0); }
            case "power_absorption" -> { StyleOps.effect(t, MobEffects.WEAKNESS, 80, 1); player.heal(1); }
            case "superspeed", "shapeshifting" -> { for (int i = 1; i <= 2; i++) Casts.start(later(player, i * 3, () -> { if (t.isAlive()) strike(player, t, damage(player, .5), from); })); }
            case "empathic_mimicry" -> level.sendParticles(ParticleTypes.END_ROD, t.getX(), t.getY(.6), t.getZ(), 6, .2, .3, .2, .03);
            default -> StyleOps.effect(t, MobEffects.WITHER, 30, 0);
        }
    }

    @Override protected void cancel() { show(player, Piece.WW_SELF, player.getEyePosition(), player.getEyePosition(), 1, player, -1); }
}

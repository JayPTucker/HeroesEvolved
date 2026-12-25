package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.ProjectileRanges;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.electro.ElectroMoves.Move;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.grid.GridDisruption;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;
import static com.jayptucker.heroesevolved.electro.ElectroGeometry.*;

/**
 * Chain Lightning. The leader leaves the hand on the release and the blow lands with the return stroke
 * ({@link ElectroGeometry#LEADER_TICKS}); whoever it lands on joins the line. Held, it is Live Current: a stream that stays on
 * one body and winds another turn round it every half second.
 */
final class Bolts {
    private static final int STREAM = 80, WINDS = 10;

    private Bolts() {}

    static boolean press(ServerPlayer p, Press how) {
        if (Sparks.throwSpear(p)) return true;
        Vec3 palm = ElectroMoves.hand(p);
        switch (how) {
            case TAP -> {
                ElectroMoves.pose(p, ArmPose.ELECTRO_DRAW, Press.HOLD + 1);
                ElectroMoves.show(p, Piece.ELECTRO_DRAW, palm, palm, 1, p);
                Casts.start(new Draw(p));
            }
            case DODGE -> {
                LivingEntity foe = ElectroMoves.attacker(p, 24);
                loose(p, foe == null ? List.of() : List.of(foe), 2, false, false);
            }
            case AIR -> loose(p, aimed(p, 2), 1, false, false);
            case SPRINT -> loose(p, aimed(p, 1), 1, true, false);
            case SNEAK -> loose(p, List.of(), 1, false, true);
        }
        return true;
    }

    /** The first foe on the aim, and (for a bolt that forks) the nearest others to that. */
    private static List<LivingEntity> aimed(ServerPlayer p, int most) {
        LivingEntity first = Targeting.livingEntityInRange(p, ProjectileRanges.CHAIN_LIGHTNING, ClipContext.Fluid.NONE, t -> StyleHits.hostile(p, t));
        List<LivingEntity> out = new ArrayList<>();
        if (first == null) return out;
        out.add(first);
        Vec3 c = Casts.centre(first), eye = p.getEyePosition();
        if (most > 1) StyleHits.foes(p, c, 9).stream().filter(t -> t != first && ElectroService.visible(p, eye, Casts.centre(t)))
                // One that isn't on the line yet is worth more than one that is.
                .sorted(Comparator.comparingDouble(t -> t.distanceToSqr(first) + (Circuit.on(p, t) ? 40 : 0))).limit(most - 1).forEach(out::add);
        return out;
    }

    /** The hand is back behind the hip. A tap lets it go; held past {@link Press#HOLD} it opens into the stream. */
    static final class Draw extends ElectroMoves.Busy {
        private LivingEntity on;
        private int streaming, winds;
        Draw(ServerPlayer p) { super(p); }

        @Override protected boolean tick() {
            boolean held = Press.held(p, Move.CHAIN.key);
            if (streaming == 0) {
                if (!held) { Bolts.loose(p, aimed(p, ElectroMoves.has(p, "fork") ? 2 : 1), 1, false, false); return false; }
                if (age < Press.HOLD) return true;
                ElectroMoves.pose(p, ArmPose.ELECTRO_STREAM, STREAM + 10);
                ElectroMoves.flag(p, ElectroMoves.STREAMING, true);
                ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_ARC.get(), .7F, 1);
            }
            if (!held || ++streaming > STREAM || p.isInWaterOrBubble() && !ElectroMoves.has(p, "insulated")) return false;
            if (streaming % 4 == 0) {
                if (!OverexertionService.drain(p, 3)) return false;
                if (!OverexertionService.straining(p)) MasteryService.awardEnergySpent(p, 3);
            }
            if (streaming % 2 == 0) pulse(streaming % 4 == 0);
            return true;
        }

        @Override protected void end() {
            if (streaming == 0) return;
            ElectroMoves.flag(p, ElectroMoves.STREAMING, false);
            ElectroMoves.unpose(p);
            ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_POWER_DOWN.get(), .45F, 1.15F);
        }

        private boolean keeps(LivingEntity t, double range) {
            return t != null && t.isAlive() && t.distanceTo(p) <= range + 2 && p.hasLineOfSight(t)
                    && Casts.centre(t).subtract(p.getEyePosition()).normalize().dot(p.getLookAngle()) >= TETHER_HOLD;
        }

        private void pulse(boolean strikes) {
            double range = ProjectileRanges.LIVE_CURRENT;
            Vec3 eye = p.getEyePosition(), aim = p.getLookAngle();
            // Once on a body it bends after it, and lets go only when the body is well off the aim, out of reach or out of sight.
            if (!keeps(on, range)) {
                on = Targeting.livingEntityInRange(p, range, ClipContext.Fluid.NONE, t -> StyleHits.hostile(p, t));
                if (on == null) on = Targeting.livingEntityInRange(p, 8, ClipContext.Fluid.NONE, t -> t != p && Allies.allied(p, t));
            }
            BlockHitResult hit = on != null ? null : level.clip(new ClipContext(eye, eye.add(aim.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            Vec3 end = on != null ? Casts.centre(on) : hit.getLocation();
            // The seed carries the tethered body, so the drawn channel follows it between pulses.
            ElectroMoves.show(p, Piece.ELECTRO_CURRENT, ElectroMoves.hand(p), end, Rungs.RUNGS.surging(p) ? 1.55 : 1, p, on != null ? on.getId() : -1);
            if (!strikes) return;
            if (on != null && !StyleHits.hostile(p, on)) {
                // Give it back: a friend's suit and tools fill, and a friend whose fuse has blown is on their feet again.
                ElectroNodes.fillSuit(on, .04);
                if (on instanceof ServerPlayer friend) Rungs.RUNGS.jumpStart(friend);
            } else if (on != null) {
                ElectroService.shock(p, on, ElectroMoves.damage(p, 1.2), true);
                // Current locks the muscles: the target seizes and twitches.
                on.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, 4, false, false));
                if (on instanceof Mob mob) mob.getNavigation().stop();
                if (streaming >= winds) { winds = streaming + WINDS - 2; Circuit.link(p, on, 1, false); }
            } else if (hit.getType() == HitResult.Type.BLOCK) {
                // Held on a machine, it is a charger: half a bolt's worth on every pulse, five a second.
                if (GridDisruption.charge(p, level, hit.getBlockPos(), COMMON.gridLightningCharge.get() / 2) > 0) Rungs.RUNGS.jumpStart(p);
                if (streaming % 12 == 0) {
                    ElectroService.energize(level, hit.getBlockPos(), p, 0);
                    Conduction.intoBlock(p, level, hit.getBlockPos(), hit.getLocation(), ElectroMoves.damage(p, 2));
                }
            }
            ElectroService.flashLight(level, end, 3);
            level.playSound(null, end.x, end.y, end.z, ModSounds.ELECTRO_ZAP.get(), net.minecraft.sounds.SoundSource.PLAYERS, .3F, .95F + level.random.nextFloat() * .15F);
        }
    }

    /**
     * Lets the bolt go at {@code targets} (each gets its own channel from the hand), or at whatever the eye is on.
     * {@code jumps}: it leaps on to one more by itself. {@code thing}: it is meant for a block, which joins the line.
     */
    static void loose(ServerPlayer p, List<LivingEntity> targets, int turns, boolean jumps, boolean thing) {
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle(), hand = ElectroMoves.hand(p);
        var level = p.serverLevel();
        if (targets.isEmpty()) {
            LivingEntity friend = thing ? null : Targeting.livingEntityInRange(p, 24, ClipContext.Fluid.NONE, t -> t != p && t instanceof net.minecraft.world.entity.player.Player && Allies.allied(p, t));
            if (friend != null) { Casts.start(new Bolt(p, friend, turns, 0)); channel(p, hand, Casts.centre(friend), .7, false); }
            else {
                BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(aim.scale(ProjectileRanges.CHAIN_LIGHTNING)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
                boolean miss = hit.getType() != HitResult.Type.BLOCK;
                Casts.start(new Ground(p, hit, thing));
                channel(p, hand, hit.getLocation(), miss ? .6 : 1, miss);
            }
        }
        for (LivingEntity t : targets) {
            Casts.start(new Bolt(p, t, turns, jumps ? 1 : 0));
            channel(p, hand, Casts.centre(t), turns > 1 ? 1.4 : targets.size() > 1 ? .85 : 1, false);
        }
        ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_ZAP.get(), .6F, 1);
        ElectroMoves.sound(p, p.position(), SoundEvents.COPPER_BULB_TURN_ON, .7F, 1.6F);
        ElectroMoves.pose(p, ArmPose.ELECTRO_CAST, 12);
    }

    private static void channel(ServerPlayer p, Vec3 from, Vec3 to, double size, boolean miss) {
        // The seed's lowest bit is the miss (ElectroArt reads it); the rest shapes the channel.
        seeded(p.serverLevel(), Piece.ELECTRO_BOLT, from, to, size, p, p.getRandom().nextInt() << 1 | (miss ? 1 : 0));
    }

    /** One in flight at a body, and what it leaps on to. */
    static final class Bolt extends ElectroMoves.Current {
        private LivingEntity t;
        private final int turns;
        private int jumps, due = LEADER_TICKS, hop;
        private final Set<LivingEntity> struck = new HashSet<>();
        Bolt(ServerPlayer p, LivingEntity t, int turns, int jumps) { super(p); this.t = t; this.turns = turns; this.jumps = jumps; }

        @Override protected boolean tick() {
            if (age < due) return true;
            if (!t.isAlive() || t.level() != level) return false;
            if (!StyleHits.hostile(p, t)) { Circuit.link(p, t, 1, false); return false; }
            struck.add(t);
            ElectroService.shock(p, t, ElectroMoves.damage(p, BOLT * (hop > 0 ? .8 : 1) * (ElectroMoves.has(p, "heavy_gauge") ? 1.15 : 1)));
            if (hop == 0) ElectroService.flashLight(level, Casts.centre(t), 3);
            int free = turns - 1;
            if (Circuit.link(p, t, 1, false) && free > 0) Circuit.link(p, t, free, true);
            if (jumps-- <= 0) return false;
            LivingEntity from = t;
            LivingEntity next = StyleHits.foes(p, Casts.centre(from), 8).stream().filter(o -> !struck.contains(o) && ElectroService.visible(p, Casts.centre(from), Casts.centre(o)))
                    .min(Comparator.comparingDouble(from::distanceToSqr)).orElse(null);
            if (next == null) return false;
            // The dart leader dances on now (its seed the hop's number); it lands, and shocks, HOP_GAP ticks later.
            seeded(level, Piece.ELECTRO_HOP, Casts.centre(from), Casts.centre(next), 1, null, ++hop);
            t = next; due = age + HOP_GAP;
            return true;
        }
    }

    /** One on its way to a block, or out into the open. */
    static final class Ground extends ElectroMoves.Current {
        private final BlockHitResult hit;
        private final boolean joins;
        Ground(ServerPlayer p, BlockHitResult hit, boolean joins) { super(p); this.hit = hit; this.joins = joins; }

        @Override protected boolean tick() {
            if (age < LEADER_TICKS) return true;
            if (hit.getType() != HitResult.Type.BLOCK || !level.hasChunkAt(hit.getBlockPos())) return false;
            Vec3 at = hit.getLocation();
            seeded(level, Piece.ELECTRO_CONTACT, at, at.add(Vec3.atLowerCornerOf(hit.getDirection().getNormal())), 1, null, (int) (level.getGameTime() % 997));
            ElectroGeometry.show(level, Piece.ELECTRO_PULSE, at, at, 1.2, null, 2);
            ElectroService.flashLight(level, at, 3);
            if (joins) { Circuit.linkBlock(p, hit.getBlockPos()); return false; }
            // A lever, a door or a lamp is worked from here (Remote Hand); anything else takes the charge.
            if (ElectroMachines.struck(p, hit)) return false;
            ElectroService.energize(level, hit.getBlockPos(), p, COMMON.gridLightningCharge.get());
            Conduction.intoBlock(p, level, hit.getBlockPos(), at, ElectroMoves.damage(p, BOLT));
            return false;
        }
    }
}

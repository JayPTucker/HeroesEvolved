package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.Elements;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.Comparator;
import java.util.List;

/** The tree's skills that go on a key, and Pillar of Flame. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class PyroNodes {
    static final int LASH = 12, MANTLE = 160, PILLAR_WAIT = 12000, PILLAR_NEEDS = 3;
    static final double LASH_REACH = 20, MANTLE_REACH = 3;
    private static final ResourceLocation PILLAR = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "pyrokinesis_pillar");

    private PyroNodes() {}

    static boolean canUse(ServerPlayer p, String mechanic) {
        if (p.isSpectator() || !PyroMoves.free(p)) return false;
        return switch (mechanic) {
            case "ember_lash" -> lashed(p) != null || refuse(p, "nobody_to_lash");
            case "flashover" -> !fuel(p).isEmpty() || refuse(p, "flashover_nothing");
            case "wingbeat" -> Wingbeat.canUse(p);
            case "phoenix" -> !PhoenixService.active(p);
            default -> true;
        };
    }
    private static boolean refuse(ServerPlayer p, String why) { PyroMoves.say(p, "pyro.heroesevolved." + why); return false; }

    static boolean activate(ServerPlayer p, String mechanic) {
        int tier = Math.max(1, MimicryService.workingTier(p, ModAbilities.PYROKINESIS_ID));
        return switch (mechanic) {
            case "ember_lash" -> lash(p);
            case "ember_mine" -> Mines.plant(p);
            case "flashover" -> flashover(p);
            case "heat_mantle" -> { Casts.stop(p, Mantle.class); Casts.start(new Mantle(p)); yield true; }
            case "cauterize" -> cauterize(p);
            case "fire_shepherd" -> shepherd(p);
            case "wingbeat" -> Wingbeat.cast(p, tier);
            case "phoenix" -> PhoenixService.activate(p, tier);
            default -> false;
        };
    }

    // ---- Kindler

    private static LivingEntity lashed(ServerPlayer p) {
        return Targeting.livingEntityInSight(p, LASH_REACH, t -> PyroService.hostile(p, t) && PyroService.exposed(p, p.getEyePosition(), Casts.centre(t)));
    }

    private static boolean lash(ServerPlayer p) {
        LivingEntity foe = lashed(p);
        if (foe == null) return false;
        PyroMoves.pose(p, ArmPose.FIRE_LASH, 18);
        PyroMoves.sound(p, p.position(), SoundEvents.FIRECHARGE_USE, .9F, 1.4F);
        PyroService.burn(p, foe, PyroMoves.damage(p, 4), 6);
        Casts.start(new Lash(p, foe));
        return true;
    }

    /** Reeled in to where they are looking now, three blocks off: on top of its friends, if that is where they look. */
    static final class Lash extends PyroMoves.Fire {
        private final LivingEntity foe; private final boolean boss;
        Lash(ServerPlayer p, LivingEntity foe) { super(p); this.foe = foe; boss = Casts.boss(foe); }
        @Override protected boolean tick() {
            if (!foe.isAlive() || foe.level() != level || foe.distanceToSqr(p) > 40 * 40) return false;
            if (age % 3 == 1) PyroMoves.show(p, Piece.PYRO_LASH, PyroMoves.hand(p), Casts.centre(foe), PyroMoves.hue(p, 1), p);
            Vec3 to = p.position().add(StyleHits.level(p).scale(3)), way = to.subtract(foe.position());
            boolean there = way.horizontalDistance() < 1.2;
            if (!boss && !there) Casts.move(foe, way.multiply(1, 0, 1).normalize().scale(Math.min(1.15, .25 + way.horizontalDistance() * .16)).add(0, way.y > .5 ? .35 : .08, 0));
            if (!there && age < LASH) return true;
            if (!boss) Casts.move(foe, Vec3.ZERO);
            Embers.starve(p, foe);
            return false;
        }
    }

    /** The burning foes a Flashover would put out now, the nearest first. */
    static List<LivingEntity> fuel(ServerPlayer p) {
        return StyleHits.foes(p, p.getEyePosition(), PyroGeometry.FLASHOVER_RANGE).stream()
                .filter(t -> (t.isOnFire() || Embers.dark(p, t)) && p.hasLineOfSight(t)).sorted(Comparator.comparingDouble(t -> t.distanceToSqr(p))).limit(PyroGeometry.FLASHOVER_SPOTS).toList();
    }

    /** Arms wide: every burning foe in sight goes dark at once, and then at once they open. */
    private static boolean flashover(ServerPlayer p) {
        List<LivingEntity> burning = fuel(p);
        if (burning.isEmpty()) return false;
        PyroMoves.pose(p, ArmPose.PYRO_WIDE, PyroGeometry.FLASHOVER_WARNING + 12);
        PyroMoves.sound(p, p.position(), SoundEvents.PLAYER_BREATH, 1.4F, .5F);
        for (LivingEntity t : burning) {
            Embers.starve(p, t, t.getRemainingFireTicks(), true);
            PyroMoves.show(p, Piece.PYRO_FLASHOVER, PyroMoves.hand(p), t.position(), PyroGeometry.BURST_RADIUS, p);
        }
        PyroMoves.after(p, PyroGeometry.FLASHOVER_WARNING, () -> Embers.open(p, burning));
        return true;
    }

    // ---- Blue Flame

    /** Shots burn up before they arrive, and each is another breath: it goes out of them again as a spark. */
    static final class Mantle extends PyroMoves.Fire {
        int held;
        Mantle(ServerPlayer p) {
            super(p);
            PyroMoves.pose(p, ArmPose.FIRE_SWEEP, 18);
            PyroMoves.sound(p, p.position(), SoundEvents.FIRECHARGE_USE, .9F, .7F);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, MANTLE, 0, false, false));
        }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (p.isInWaterOrBubble()) return false;
            if (age % 2 == 0) held = Math.min(PyroGeometry.ribs(PyroMoves.level(p)), held + PyroService.eatProjectiles(p, p.getEyePosition(), MANTLE_REACH, true));
            if (age % 5 == 1) PyroMoves.show(p, Piece.PYRO_MANTLE, p.position(), p.position(), PyroMoves.hue(p, 2.55), p, held);
            if (age % 20 == 0) for (LivingEntity t : StyleHits.foes(p, p.position().add(0, 1, 0), 2.5)) if (!t.isOnFire() && Embers.dark(t) == null) PyroService.kindle(p, t, 3);
            if (age < MANTLE) return true;
            spill(p);
            return false;
        }
    }
    /** Breathing out lets go of every shot a mantle has burned: each finds somebody. */
    static void spill(ServerPlayer p) {
        Mantle mantle = Casts.running(p, Mantle.class);
        if (mantle == null || mantle.held == 0) return;
        Vec3 from = Casts.centre(p);
        int n = mantle.held;
        mantle.held = 0;
        List<LivingEntity> near = StyleHits.foes(p, from, 16).stream().filter(t -> PyroService.exposed(p, from, Casts.centre(t))).sorted(Comparator.comparingDouble(t -> t.distanceToSqr(p))).toList();
        for (int i = 0; i < n && !near.isEmpty(); i++) {
            LivingEntity t = near.get(i % near.size());
            PyroMoves.show(p, Piece.PYRO_SPARK, from, Casts.centre(t), PyroMoves.hue(p, 1), null);
            PyroMoves.after(p, 6 + i, () -> { if (t.isAlive()) PyroService.burn(p, t, PyroMoves.damage(p, 1.5), 4); });
        }
    }

    // ---- Phoenix

    /** A flame that closes a friend's wounds, or their own. */
    private static boolean cauterize(ServerPlayer p) {
        LivingEntity friend = Targeting.livingEntityInSight(p, 5, t -> t != p && PyroService.friendly(p, t) && (t.getHealth() < t.getMaxHealth() || t.isOnFire()
                || t.getActiveEffects().stream().anyMatch(e -> !e.getEffect().value().isBeneficial())));
        LivingEntity body = friend == null ? p : friend;
        for (MobEffectInstance effect : List.copyOf(body.getActiveEffects())) if (!effect.getEffect().value().isBeneficial()) body.removeEffect(effect.getEffect());
        body.heal((float) (6 * com.jayptucker.heroesevolved.newpower.NewPowers.grown(PyroMoves.level(p))));
        body.clearFire();
        if (body instanceof ServerPlayer other) Breaths.BREATHS.breathe(other);
        PyroMoves.show(p, Piece.PYRO_CAUTERIZE, body.position(), body.getEyePosition(), 1.4, body);
        if (body != p) PyroMoves.show(p, Piece.PYRO_SHEPHERD, PyroMoves.hand(p), Casts.centre(body), 1, null);
        PyroMoves.pose(p, ArmPose.FIRE_CAUTERIZE, 24);
        PyroMoves.sound(p, body.position(), SoundEvents.FIRE_EXTINGUISH, .8F, 1.3F);
        return true;
    }

    /** Calls in every fire near them, off friends, walls and trees, and is healed by each. */
    private static boolean shepherd(ServerPlayer p) {
        var level = p.serverLevel();
        int drawn = 0, rescued = 0;
        for (BlockPos pos : BlockPos.withinManhattan(p.blockPosition(), 9, 5, 9)) {
            if (drawn >= 32) break;
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(BlockTags.FIRE) || !WorldMutationPolicy.canEdit(p, level, pos)) continue;
            level.removeBlock(pos.immutable(), false);
            if (drawn++ % 3 == 0) PyroMoves.show(p, Piece.PYRO_SHEPHERD, Vec3.atCenterOf(pos), PyroMoves.hand(p), PyroMoves.hue(p, .6), p);
        }
        for (LivingEntity friend : Casts.friends(p, p.position(), 8, false)) {
            if (friend.isOnFire()) {
                friend.clearFire(); friend.heal(3); rescued++;
                PyroMoves.show(p, Piece.PYRO_SHEPHERD, Casts.centre(friend), PyroMoves.hand(p), .65, p);
            }
            if (CryoService.isFrozen(friend)) CryoService.releaseEntity(friend);
            friend.setTicksFrozen(0);
        }
        p.heal(drawn * .5F + rescued * 2);
        if (drawn > 0) PlayerEnergyService.restore(p, Math.min(40, drawn * 2));
        PyroMoves.pose(p, ArmPose.FIRE_SHEPHERD, 24);
        PyroMoves.sound(p, p.position(), SoundEvents.FIRE_EXTINGUISH, 1, .8F);
        PyroMoves.say(p, "pyro.heroesevolved.shepherd", drawn + rescued);
        return true;
    }

    /** Pillar of Flame: they fall with three breaths held or more, go out, and come back burning. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void died(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer p) || p.isSpectator() || event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)
                || !PyroMoves.mine(p) || !PyroMoves.has(p, "pillar_of_flame") || Embers.breaths(p) < PILLAR_NEEDS
                || p.isInWaterOrBubble() || Elements.doused(p) || CooldownService.isOnCooldown(p, PILLAR)) return;
        event.setCanceled(true);
        CooldownService.startCooldown(p, PILLAR, PILLAR_WAIT);
        // It takes every breath they were holding.
        Embers.forget(p);
        p.setHealth(8);
        p.clearFire();
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 4, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200, 0, false, false));
        PyroMoves.pose(p, ArmPose.FIRE_RISE, (int) PyroMotion.RISE_DOWN);
        PyroMoves.show(p, Piece.PYRO_PILLAR, p.position(), p.position().add(0, 6, 0), 1.6, p);
        PyroMoves.sound(p, p.position(), SoundEvents.FIRE_EXTINGUISH, 1.4F, .5F);
        PyroMoves.say(p, "pyro.heroesevolved.pillar");
        Vec3 at = p.position();
        PyroMoves.after(p, 14, () -> {
            PyroMoves.sound(p, at, SoundEvents.BLAZE_SHOOT, 1.8F, .5F);
            for (LivingEntity t : StyleHits.foes(p, at.add(0, .9, 0), 4)) { PyroService.burn(p, t, PyroMoves.damage(p, 5), 6); StyleHits.away(t, at, p.getLookAngle(), .8, .3); }
        });
    }

    static void tick(MinecraftServer server) { Wingbeat.tick(server.overworld().getGameTime()); }
    static void forget(ServerPlayer p) { Wingbeat.forget(p); PhoenixService.forget(p); }
    static void clear() { Wingbeat.clear(); }
}

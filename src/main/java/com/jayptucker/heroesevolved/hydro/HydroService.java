package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.Elements;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.flight.FlightSkillService;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * What everything of Hydrokinesis's shares: who it may touch, how a blow of water lands, what it does to fire and lava, what
 * the sea does for its own, and the awakening. Where the water is belongs to {@link Waters}, how much of it there is to
 * {@link Tides}, and the moves start in {@link HydroMoves}.
 */
public final class HydroService {
    private static int powerDamageDepth;

    private HydroService() {}

    public static boolean isHydrokinetic(ServerPlayer player) {
        return PlayerAbilityService.getData(player).assignedPower()
                .filter(entry -> entry.getKey().equals(ModAbilities.HYDROKINESIS_ID) && entry.getValue().isUnlocked())
                .isPresent() && !EclipseService.arePowersSuppressed(player);
    }

    /** True while one of this power's own hits is landing, so passives that react to blows don't stack on top. */
    public static boolean isDealingPowerDamage() { return powerDamageDepth > 0; }

    /** Health a second in water and in rain. */
    static final float WATER_HEAL = .75F, RAIN_HEAL = .5F;
    /** Extra stamina recovery a second in water and in rain. */
    static final double WATER_STAMINA = 2, RAIN_STAMINA = 1;

    /** Water and rain feed a hydrokinetic's stamina, as a storm feeds an electrokinetic's. */
    public static double seaEnergyBonus(ServerPlayer player) {
        if (!isHydrokinetic(player) || Elements.dried(player)) return 0;
        return player.isInWaterOrBubble() ? WATER_STAMINA : player.isInWaterRainOrBubble() ? RAIN_STAMINA : 0;
    }

    public static boolean canBend(ServerPlayer player) { return PowerRules.canAct(player); }
    /** Whether their whirlpool has stood up into a waterspout. */
    public static boolean storming(ServerPlayer player) { return Whirls.storming(player); }

    // ---- Who is hit, and how water hits

    public static boolean hostile(ServerPlayer player, LivingEntity target) {
        return !(target instanceof AbstractVillager) && FlightSkillService.hostile(player, target);
    }
    public static boolean friend(ServerPlayer player, LivingEntity target) {
        return FlightSkillService.isFriend(player, target) || target instanceof AbstractVillager;
    }
    static List<LivingEntity> enemies(ServerPlayer player, Vec3 center, double radius) {
        return player.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius),
                        target -> target != player && hostile(player, target) && Targeting.reachSqr(target, center) <= radius * radius)
                .stream().limit(32).toList();
    }
    /** Water passes through water: only solid blocks give cover. */
    static boolean exposed(ServerPlayer owner, Vec3 from, Vec3 to) {
        return owner.serverLevel().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, owner)).getType() == HitResult.Type.MISS;
    }

    /** One hit of water: it lands, and it drenches. Brine Edge: on a body it has frozen, twice as hard, and the ice breaks. */
    public static void hit(ServerPlayer player, LivingEntity target, float damage) {
        if (!hostile(player, target) || !target.isAlive()) return;
        if (HydroMoves.has(player, "hydro_brine_edge") && CryoService.isFrozen(target)) { damage *= 2; CryoService.releaseEntity(target); }
        powerDamageDepth++;
        try {
            target.invulnerableTime = 0;
            target.hurt(player.damageSources().playerAttack(player), damage);
        } finally {
            powerDamageDepth--;
        }
        soak(target, 120);
    }
    public static void soak(LivingEntity target, int ticks) {
        target.addEffect(new MobEffectInstance(ModItems.SOAKED, ticks, 0, false, false, true));
        if (target.isOnFire()) target.clearFire();
    }
    public static boolean soaked(LivingEntity target) { return target.hasEffect(ModItems.SOAKED); }

    /** Washes off one harmful effect. */
    static void cleanse(LivingEntity target) {
        for (MobEffectInstance effect : List.copyOf(target.getActiveEffects()))
            if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) { target.removeEffect(effect.getEffect()); return; }
    }

    /**
     * Water poured over the world where it lands: fire goes out, lava hardens. Only where the player may build. Returns how
     * many fires went out; lava dries the water that touched it ({@link Waters#dry}).
     */
    static int douse(ServerPlayer player, Vec3 at, int radius) {
        ServerLevel level = player.serverLevel();
        BlockPos center = BlockPos.containing(at);
        int out = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -1, -radius), center.offset(radius, 1, radius))) {
            if (!level.hasChunkAt(pos)) continue;
            BlockState state = level.getBlockState(pos);
            boolean fire = state.is(BlockTags.FIRE), lava = !fire && level.getFluidState(pos).is(FluidTags.LAVA);
            if (!fire && !lava || !level.mayInteract(player, pos)) continue;
            BlockState into = fire ? Blocks.AIR.defaultBlockState() : (level.getFluidState(pos).isSource() ? Blocks.OBSIDIAN : Blocks.COBBLESTONE).defaultBlockState();
            if (!WorldMutationPolicy.place(player, level, pos.immutable(), into)) continue;
            if (out++ < 4) level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .5F, 1.4F);
            if (lava) Waters.dry(player);
        }
        return out;
    }

    static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) { HydroMoves.sound(player, player.position(), sound, volume, pitch); }

    // ---- The sea's own child

    /** Every tick for an awakened hydrokinetic: water and rain mend and carry them, and flames dry what is at their waist. */
    public static void playerTick(ServerPlayer player) {
        Waters.of(player);
        if (player.tickCount % 10 != 0) return;
        boolean inWater = player.isInWaterOrBubble(), rain = !inWater && player.isInWaterRainOrBubble();
        if (inWater) {
            player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 60, 0, true, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 60, 0, true, false, true));
            if (HydroMoves.has(player, "hydro_1_2") && player.isEyeInFluid(FluidTags.WATER))
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, true, false, true));
        }
        if (player.tickCount % 20 != 0) return;
        float heal = inWater ? WATER_HEAL : rain ? RAIN_HEAL : 0;
        if (heal > 0 && player.getHealth() < player.getMaxHealth()) player.heal(heal);
        if (inWater && HydroMoves.has(player, "hydro_2_0")) { player.heal(heal); cleanse(player); }
    }

    /** Losing the power, a respec or a new dimension: everything running stops and the water is gone. */
    public static void forget(ServerPlayer player) { HydroMoves.forget(player); }

    /** Their powers changed: whoever doesn't work water any more has none, or it would stay round a body that can't use it. */
    public static void powerChanged(ServerPlayer player) { if (!HydroMoves.mine(player)) HydroMoves.forget(player); }

    public static void clear() { HydroMoves.clear(); }

    // ---- The awakening

    /**
     * The awakening (December 2026; only near water, {@code Danger.nearWater}). Alone, the water spirals up round the
     * bender and breaks outward as a wave at {@link HydroGeometry#AWAKEN_FLING}: everything it reaches is thrown back,
     * and anything under the kill line ({@code Danger.LETHAL}) is drowned outright. For an ally, a geyser bursts under
     * each of their attackers and throws it into the air.
     */
    public static void awaken(ServerPlayer player, LivingEntity ward, List<LivingEntity> threats) {
        for (Waters.Body b : Waters.of(player)) if (b.away()) Waters.home(b);
        HydroMoves.pose(player, ArmPose.WATER_AWAKEN, 30);
        ServerLevel level = player.serverLevel();
        if (ward != player) {
            HydroGeometry.show(level, Piece.HYDRO_AWAKEN, player.position(), ward.position(), 2, player);
            int marked = 0;
            for (LivingEntity threat : threats) {
                if (!threat.isAlive() || !hostile(player, threat) || marked++ >= HydroGeometry.AWAKEN_GEYSERS) continue;
                // The spot is fixed as the mark goes down: the geyser bursts there.
                Vec3 spot = com.jayptucker.heroesevolved.styles.StyleOps.ground(level, threat.position().add(0, .2, 0));
                HydroGeometry.show(level, Piece.HYDRO_GEYSER_MARK, spot, spot, HydroGeometry.GEYSER_RADIUS, null);
                com.jayptucker.heroesevolved.combat.PowerCombos.later(player.getServer(), HydroGeometry.GEYSER_DELAY,
                        () -> awakenGeyser(player, level, spot));
            }
            sound(player, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 1.4F, .8F);
        } else {
            Vec3 at = player.position();
            HydroGeometry.show(level, Piece.HYDRO_AWAKEN, at, at, HydroGeometry.AWAKEN_REACH, player);
            com.jayptucker.heroesevolved.combat.PowerCombos.later(player.getServer(), HydroGeometry.AWAKEN_FLING,
                    () -> awakenWave(player, at));
        }
        sound(player, SoundEvents.GENERIC_SPLASH, 1.5F, .6F);
        sound(player, SoundEvents.CONDUIT_ACTIVATE, 1, .9F);
        Tides.TIDES.sync(player, true);
    }

    /** The awakening's wave breaking outward from {@code at}: everything in its reach thrown back, the weak drowned. */
    private static void awakenWave(ServerPlayer player, Vec3 at) {
        if (player.isRemoved() || !player.isAlive()) return;
        ServerLevel level = player.serverLevel();
        for (LivingEntity threat : com.jayptucker.heroesevolved.intro.Danger.threats(player, player, HydroGeometry.AWAKEN_REACH)) {
            if (!hostile(player, threat)) continue;
            soak(threat, 120);
            if (com.jayptucker.heroesevolved.intro.Danger.strike(player, threat, player.damageSources().playerAttack(player),
                    HydroGeometry.AWAKEN_WAVE_DAMAGE)) continue;
            Vec3 out = threat.position().subtract(at).multiply(1, 0, 1);
            StyleMotion.push(threat, (out.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : out.normalize()).scale(1.6).add(0, .55, 0));
        }
        HydroMoves.sound(player, at, SoundEvents.GENERIC_SPLASH, 2, .5F);
        HydroMoves.sound(player, at, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.6F, .7F);
        CameraShakePayload.sendAround(level, at, 20, .45F, 10);
        douse(player, at, (int) HydroGeometry.AWAKEN_REACH);
    }

    /** One of the awakening's geysers under an ally's attacker: whatever stands on the spot is thrown into the air. */
    private static void awakenGeyser(ServerPlayer player, ServerLevel level, Vec3 spot) {
        if (player.isRemoved() || player.level() != level) return;
        double radius = HydroGeometry.GEYSER_RADIUS;
        for (LivingEntity target : enemies(player, spot.add(0, 1, 0), radius + 1.5)) {
            if (target.position().subtract(spot).horizontalDistance() > radius + target.getBbWidth() * .5
                    || target.getY() < spot.y - 1.5 || target.getY() > spot.y + 3) continue;
            hit(player, target, HydroGeometry.AWAKEN_GEYSER_DAMAGE);
            StyleMotion.push(target, new Vec3(0, 1.35, 0).add(target.getDeltaMovement().multiply(.3, 0, .3)));
        }
        HydroGeometry.show(level, Piece.HYDRO_GEYSER, spot, spot, radius, null);
        HydroMoves.sound(player, spot, SoundEvents.GENERIC_SPLASH, 1.5F, .7F);
        HydroMoves.sound(player, spot, SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 1.5F, 1.1F);
        CameraShakePayload.sendAround(level, spot, 12, .2F, 5);
    }
}

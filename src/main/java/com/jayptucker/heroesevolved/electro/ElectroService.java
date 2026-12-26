package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.flight.FlightSkillService;
import com.jayptucker.heroesevolved.grid.GridDisruption;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;
import static com.jayptucker.heroesevolved.electro.ElectroGeometry.*;

/**
 * What every use of current shares, whoever throws it (the five moves in {@link ElectroMoves}, the fists, the tree, a combo, a
 * coated blade): one hit and what it answers with ({@link #shock}), a block taking a charge, the light and thunder of a strike,
 * and what water and lightning do to the electrokinetic themselves. The rule of the power is {@link Circuit}'s, and what they
 * carry is {@link Rungs}'.
 */
public final class ElectroService {
    /** The rungs at home as a share of a hundred, and what other systems call half full and full ({@link ChargeBoost}, an EMP). */
    public static final int MAX_CHARGE = 100, CHARGED = 50;
    public static final int STATIC_TOUCH_UNLOCK_LEVEL = 2;
    public static final int STATIC_TOUCH_ENERGY_COST = 4;
    private static final int ELECTRIC_TINT = 0x5555AAFF;

    /** Light blocks placed for a lightning flash, and when each goes dark again. */
    private static final Map<ServerLevel, Map<BlockPos, Long>> LIGHTS = new HashMap<>();
    private static int powerDamageDepth;

    private ElectroService() {}

    public static boolean isDealingPowerDamage() { return powerDamageDepth > 0; }
    public static boolean canStartCast(ServerPlayer player) { return ElectroMoves.free(player); }

    // ------------------------------------------------------------------
    // The rungs, for whoever asks from outside
    // ------------------------------------------------------------------

    /** How much of what they carry is at home, out of {@link #MAX_CHARGE}; nothing for anybody else, or with the fuse blown. */
    public static int charge(ServerPlayer player) {
        if (!Rungs.RUNGS.authorized(player) || Rungs.RUNGS.spent(player)) return 0;
        return (int) Math.round(MAX_CHARGE * Rungs.RUNGS.home(player) / Math.max(1, Rungs.RUNGS.capacity(player)));
    }

    /** Takes every rung at home (another power's move drinks them, an EMP knocks them out); returns {@link #charge} as it was. */
    public static int drainCharge(ServerPlayer player) {
        int had = charge(player);
        if (had > 0) { Rungs.RUNGS.spend(player, Rungs.RUNGS.of(player)); Rungs.RUNGS.sync(player, true); }
        return had;
    }

    // ------------------------------------------------------------------
    // Passives and overexertion
    // ------------------------------------------------------------------

    /**
     * Lightning cannot hurt an electrokinetic; it feeds them: every rung comes home, and a blown fuse is mended.
     *
     * @return true when the lightning damage should be cancelled
     */
    public static boolean absorbLightning(ServerPlayer player) {
        PlayerEnergyService.restore(player, 30);
        Rungs.RUNGS.jumpStart(player);
        Rungs.RUNGS.fill(player);
        ElectroGeometry.show(player.serverLevel(), Piece.ELECTRO_JUMP, player.position(), player.position().add(0, 1, 0), 1, player);
        ElectroMoves.say(player, "electro.heroesevolved.drank_lightning");
        ScreenTintPayload.send(player, ELECTRIC_TINT, 30, ScreenTintPayload.Style.VIGNETTE);
        return true;
    }

    /** Thunderstorms charge an electrokinetic faster: bonus energy per second. */
    public static int stormEnergyBonus(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        return level.isThundering() && level.isRainingAt(player.blockPosition()) ? 2 : 0;
    }

    /** Overexertion: the electrokinetic loses control and the current lashes out at everyone. */
    public static void uncontrolledDischarge(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 center = player.position().add(0.0D, 1.0D, 0.0D);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(5.0D),
                entity -> hostile(player, entity) && Targeting.reachSqr(entity, player) <= 25
                        && visible(player, center, entity.getBoundingBox().getCenter()))) {
            drawArc(level, center, entity.getBoundingBox().getCenter(), level.getRandom());
            entity.hurt(backfire(player), 3.0F);
        }
        ElectroGeometry.show(level, Piece.ELECTRO_PULSE, player.position(), player.position(), 5, null);
        // It all goes at once: that is a blown fuse.
        Rungs.RUNGS.blow(player, 60);
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 1));
        player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 200, 1));
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.ELECTRO_POWER_DOWN.get(), SoundSource.PLAYERS, 1.0F, 0.88F);
        player.sendSystemMessage(Component.translatable("electro.heroesevolved.lost_control").withStyle(ChatFormatting.RED));
    }

    /**
     * An electrokinetic's touch carries a charge. Each melee hit they can pay for shocks and briefly stuns its target, and puts
     * it on the line.
     *
     * @return the extra damage to add, or 0 if there was no energy for it
     */
    public static float staticTouch(ServerPlayer player, LivingEntity target, int powerLevel) {
        if (!hostile(player, target) || Rungs.RUNGS.spent(player) || !PlayerEnergyService.tryConsume(player, STATIC_TOUCH_ENERGY_COST)) return 0.0F;
        MasteryService.awardEnergySpent(player, STATIC_TOUCH_ENERGY_COST);
        ServerLevel level = player.serverLevel();
        drawArc(level, hand(player, 1, .68), target.getBoundingBox().getCenter(), level.getRandom());
        ElectroGeometry.show(level, Piece.ELECTRO_PULSE, target.position(), target.position(), .8, null);
        level.playSound(null, target.getX(), target.getY(), target.getZ(),
                ModSounds.ELECTRO_ZAP.get(), SoundSource.PLAYERS, 0.45F, 1.1F);
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 3));
        // A fist or a blade puts them on, but winds no turns: those are for current meant to.
        if (!Circuit.on(player, target) && Rungs.RUNGS.home(player) > 0) Circuit.link(player, target, 1, false);
        float bonus = 3.0F + powerLevel;
        return target.isInWaterRainOrBubble() ? bonus * 1.5F : bonus;
    }

    // ------------------------------------------------------------------
    // Tick and lifecycle
    // ------------------------------------------------------------------

    static void tick(MinecraftServer server) {
        // Spent flashes are taken off the books first and put out after: putting one out updates its neighbours, and a
        // flash lit from inside that walk changed these maps under it (ConcurrentModificationException, November 2026).
        List<Map.Entry<ServerLevel, BlockPos>> spent = new ArrayList<>();
        for (var entry : LIGHTS.entrySet()) {
            ServerLevel level = entry.getKey();
            entry.getValue().entrySet().removeIf(light -> {
                if (level.getGameTime() < light.getValue()) return false;
                spent.add(Map.entry(level, light.getKey()));
                return true;
            });
        }
        LIGHTS.values().removeIf(Map::isEmpty);
        for (var light : spent) {
            ServerLevel level = light.getKey();
            if (level.isLoaded(light.getValue()) && level.getBlockState(light.getValue()).is(Blocks.LIGHT))
                level.setBlock(light.getValue(), Blocks.AIR.defaultBlockState(), 3);
        }
    }

    /** Ends what is theirs alone here and in the tree (logout, death, a new dimension, losing the power). */
    static void forget(ServerPlayer player) {
        BlackoutService.forget(player);
        ChargeBoost.forget(player);
        JOLTED.remove(player.getUUID());
        // Shocks still crawling through metal or water in their name land nothing once they've gone.
        Conduction.forget(player);
        ElectroMachines.forget(player);
        OppositesAttract.forget(player);
        CircuitBreaker.forget(player);
        BlueJet.forget(player);
    }

    /** Server stopping: put out every lightning flash and drop all state. */
    static void clear() {
        Map<ServerLevel, Map<BlockPos, Long>> lit = new HashMap<>(LIGHTS);
        LIGHTS.clear();
        lit.forEach((level, lights) -> List.copyOf(lights.keySet()).forEach(pos -> {
            if (level.isLoaded(pos) && level.getBlockState(pos).is(Blocks.LIGHT)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }));
        JOLTED.clear();
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    public static boolean hostile(ServerPlayer player, LivingEntity target) {
        return FlightSkillService.hostile(player, target);
    }

    static boolean visible(ServerPlayer player, Vec3 from, Vec3 to) {
        return player.serverLevel().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    public static void shock(ServerPlayer player, LivingEntity target, float damage) {
        shock(player, target, damage, false);
    }

    /** One electrokinetic hit. Wet targets take half again as much. Streams ignore the usual hit cooldown. */
    static void shock(ServerPlayer player, LivingEntity target, float damage, boolean continuous) {
        if (!target.isAlive()) return;
        com.jayptucker.heroesevolved.expansion.PowerReactions.electric(player, target);
        // Water carries current: anyone wet, or soaked by a hydrokinetic, takes half again as much.
        float amount = target.isInWaterRainOrBubble() || com.jayptucker.heroesevolved.hydro.HydroService.soaked(target) ? damage * 1.5F : damage;
        // Power damage uses the player-attack type for aggro and kill credit; the depth counter
        // stops Static Touch from treating it as a punch.
        powerDamageDepth++;
        try {
            if (continuous) target.invulnerableTime = 0;
            target.hurt(player.damageSources().playerAttack(player), amount);
        } finally {
            powerDamageDepth--;
        }
        // Standing in a friend's water, everyone in it has it too.
        com.jayptucker.heroesevolved.hydro.Undertows.shocked(player, target.position(), amount);
        // Dead Trigger: the current fries the gun in their hand.
        ElectroMachines.jolted(player, target);
        // Standing on or touching metal, they pass it on: it surges through the metal to everyone else touching it.
        Conduction.fromHit(player, target, amount, continuous);
        if (target.level() instanceof ServerLevel level) {
            // Every hit answers (AGENTS.md, "2.0 is the bar"): a flash where the current met the body, a
            // jagged star on that side of it and chips thrown off, riding on the body it struck.
            Vec3 centre = target.getBoundingBox().getCenter(), toward = player.getEyePosition().subtract(centre);
            toward = toward.lengthSqr() < 1e-4 ? new Vec3(0, 1, 0) : toward.normalize();
            seeded(level, Piece.ELECTRO_CONTACT, centre, centre.add(toward), Math.max(.4, target.getBbWidth()) * (continuous ? .6 : 1),
                    target, (int) (level.getGameTime() % 997));
        }
    }

    /**
     * Your own current coming back through water. Not lightning damage: lightning feeds an
     * electrokinetic, and this must not.
     */
    private static net.minecraft.world.damagesource.DamageSource backfire(ServerPlayer player) {
        return player.damageSources().magic();
    }

    static void backfireIfWet(ServerPlayer player, int powerLevel) {
        if (player.isInWaterOrBubble()) jolt(player, 1.0F + powerLevel);
    }

    /** When each electrokinetic last took their own current back through water (game time). */
    private static final Map<UUID, Long> JOLTED = new HashMap<>();

    /**
     * The one way an electrokinetic's own current comes back into them through water (Trello #272): casting while wet, or
     * standing in the water their current runs through. At most once every {@link ElectroGeometry#JOLT_GAP} ticks however
     * many ways it comes, so a cast in a pond doesn't hurt twice. Returns whether it landed.
     */
    public static boolean jolt(ServerPlayer player, float damage) {
        // Insulated: water stops turning it on them.
        if (ElectroMoves.has(player, "insulated")) return false;
        long now = player.serverLevel().getGameTime();
        Long last = JOLTED.get(player.getUUID());
        if (damage <= 0 || last != null && now - last < ElectroGeometry.JOLT_GAP && now >= last) return false;
        JOLTED.put(player.getUUID(), now);
        player.hurt(backfire(player), damage);
        player.displayClientMessage(Component.translatable("electro.heroesevolved.jolt").withStyle(ChatFormatting.RED), true);
        return true;
    }

    /**
     * Current reaching a machine works it, the way a real strike would: a lightning rod gives off a
     * redstone pulse and copper bulbs toggle, and anything that stores Forge Energy (a Mekanism cube, a
     * Thermal cell, any FE machine) is charged by {@code fe}, and Eclipse armour beside it tops up (a strike more than a
     * bolt). Nothing is broken or placed.
     */
    static void energize(ServerLevel level, BlockPos pos, ServerPlayer owner, int fe) {
        // Eclipse armour worn by the caster or a friend (or on a stand) beside it drinks the current too, up to half.
        int base = COMMON.gridLightningCharge.get();
        com.jayptucker.heroesevolved.helix.EclipseArmour.lightning(level, Vec3.atCenterOf(pos).add(0, 0.5, 0), owner,
                fe <= 0 ? com.jayptucker.heroesevolved.helix.EclipseArmour.PULSE : fe > base * 2
                        ? com.jayptucker.heroesevolved.helix.EclipseArmour.STRIKE : com.jayptucker.heroesevolved.helix.EclipseArmour.BOLT);
        for (BlockPos near : new BlockPos[] {pos, pos.above(), pos.below()}) {
            if (GridDisruption.charge(owner, level, near, fe) > 0) return;
        }
        for (BlockPos near : new BlockPos[] {pos, pos.above(), pos.below()}) {
            BlockState state = level.getBlockState(near);
            // A rod's pulse or a bulb's toggle changes the block: only where the caster may (as Conduction.surge asks).
            if ((state.getBlock() instanceof LightningRodBlock || state.getBlock() instanceof CopperBulbBlock) && owner != null
                    && !com.jayptucker.heroesevolved.effects.WorldMutationPolicy.mayAffect(owner, level, near)) continue;
            if (state.getBlock() instanceof LightningRodBlock rod) {
                rod.onLightningStrike(state, level, near);
                return;
            }
            if (state.getBlock() instanceof CopperBulbBlock) {
                level.setBlock(near, state.cycle(CopperBulbBlock.LIT), 3);
                level.playSound(null, near, state.getValue(CopperBulbBlock.LIT) ? SoundEvents.COPPER_BULB_TURN_OFF : SoundEvents.COPPER_BULB_TURN_ON,
                        SoundSource.BLOCKS, 1.0F, 1.0F);
                return;
            }
        }
    }

    /**
     * A real flash: an invisible light block for a few ticks where the lightning is, so a strike lights
     * up a dark cave or the bunker. Only ever placed in empty air, and always removed again.
     */
    static void flashLight(ServerLevel level, Vec3 at, int ticks) {
        BlockPos pos = BlockPos.containing(at);
        if (!level.isLoaded(pos) || level.isOutsideBuildHeight(pos)) return;
        Map<BlockPos, Long> lights = LIGHTS.computeIfAbsent(level, ignored -> new HashMap<>());
        if (lights.size() > 64) return;
        BlockState state = level.getBlockState(pos);
        long until = level.getGameTime() + ticks;
        if (lights.containsKey(pos)) { lights.put(pos, Math.max(lights.get(pos), until)); return; }
        if (!state.isAir()) return;
        level.setBlock(pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), 3);
        lights.put(pos.immutable(), until);
    }

    /** The first standing surface at or below a point (within a few blocks), for strikes that land beside the aim. */
    static Vec3 ground(ServerLevel level, Vec3 at) {
        return ground(level, at, 4, 6);
    }

    static Vec3 ground(ServerLevel level, Vec3 at, double up, double down) {
        BlockHitResult hit = level.clip(new ClipContext(at.add(0, up, 0), at.add(0, -down, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : at;
    }

    /**
     * A lightning bolt that is never added to the world: it only lets vanilla's lightning reactions run
     * (charged creepers, witches, zombified piglins). The strike itself is our own branched bolt, so
     * nothing ever catches fire from the terrain.
     */
    static LightningBolt reactionBolt(ServerLevel level, Vec3 position, ServerPlayer cause) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(position.x, position.y, position.z);
            bolt.setVisualOnly(true);
            bolt.setCause(cause);
        }
        return bolt;
    }

    /** The crack and the rolling thunder of a strike, heard from far away like vanilla lightning. */
    static void thunder(ServerLevel level, Vec3 at, float volume) {
        RandomSource random = level.getRandom();
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 8.0F * volume, 0.8F + random.nextFloat() * 0.2F);
        level.playSound(null, at.x, at.y, at.z, ModSounds.ELECTRO_BOLT.get(), SoundSource.WEATHER, 2.0F * volume, 0.88F + random.nextFloat() * 0.1F);
    }

    static void skyBolt(ServerPlayer owner, Vec3 impact, double height, double size, int delay) {
        ServerLevel level = owner.serverLevel();
        Vec3 floor = impact.add(0, .085, 0);
        Vec3 sky = level.clip(new ClipContext(floor, floor.add(0, height, 0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, owner)).getLocation();
        ElectroGeometry.show(level, Piece.ELECTRO_STRIKE, floor, sky, size, null, delay);
    }

    /** A jagged arc of current between two points. */
    public static void drawArc(ServerLevel level, Vec3 from, Vec3 to, RandomSource random) {
        if (from.distanceToSqr(to) < 0.0001D) return;
        ElectroGeometry.show(level, Piece.ELECTRO_ARC, from, to, 1, null);
    }
}

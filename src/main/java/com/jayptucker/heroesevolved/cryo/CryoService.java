package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.ProjectileRanges;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.AbilityRanges;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.FrozenEntityPayload;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.network.PacketDistributor;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.progression.MasteryService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Shared frost buildup, freezing touch, solid shells and shatter reactions. Chill uses
 * Minecraft's own powder-snow freezing, so frozen players see the frost
 * overlay and frozen mobs shiver. Anything frozen solid shatters when hit.
 */
public final class CryoService {
    public static final int FROST_TINT = 0x40C8F0FF;
    private static final DustParticleOptions FROST =
            new DustParticleOptions(new Vector3f(0.75F, 0.92F, 1.0F), 1.0F);
    private static final int MAXIMUM_CHILL_TICKS = 280;

    private static final Map<UUID, Long> THAW_GRACE = new HashMap<>();
    private static final Map<UUID, Frozen> FROZEN = new HashMap<>();
    private static final Map<UUID, Chilled> CHILLED = new HashMap<>();
    private static final ResourceLocation CHILL_SLOW = ResourceLocation.fromNamespaceAndPath("heroesevolved", "cryo_chill");
    private static int coldDamageDepth, shatterDamageDepth;
    private static final Map<UUID, Shell> SHELLS = new HashMap<>();
    private static final class Shell { int attempts; long last; final int required;
        Shell(int required,long now){this.required=required;last=now-4;} }

    private CryoService() {
    }

    // ------------------------------------------------------------------
    // Chill, freeze and shatter
    // ------------------------------------------------------------------

    /** Adds cold using vanilla freezing (frost overlay, shivering, slowness). */
    public static void chill(LivingEntity target, int ticks) {
        chill(target, ticks, null);
    }

    public static void chill(LivingEntity target, int ticks, ServerPlayer caster) {
        if (!(target.level() instanceof ServerLevel level) || !target.isAlive() || ticks <= 0 || immune(target)) {
            return;
        }
        target.clearFire();
        if (isFrozen(target)) return;
        Chilled previous = CHILLED.get(target.getUUID());
        int amount = Math.min(MAXIMUM_CHILL_TICKS, (previous == null ? target.getTicksFrozen() : previous.amount) + ticks);
        CHILLED.put(target.getUUID(), new Chilled(target, amount, level.getGameTime(),
                caster == null ? null : caster.getUUID()));
        target.setTicksFrozen(amount);
        slow(target, amount);
        coolFuse(target, ticks);
        if (amount < target.getTicksRequiredToFreeze() || target.getType().is(Tags.EntityTypes.BOSSES)) return;
        // A cryokinetic's cold keeps the moment (Stills); anybody else's only stops them.
        if (caster != null && CryoMoves.mine(caster)) {
            Stills.foe(caster, target);
            if (target instanceof ServerPlayer) { CHILLED.remove(target.getUUID()); slow(target, 0); target.setTicksFrozen(0); }
        } else freezeSolid(target, target instanceof ServerPlayer ? 45 : 80, caster);
    }

    /**
     * Cold-immune creatures (strays, polar bears, snow golems) and Cryokinetics shrug it off. Leather only shields a
     * player: vanilla's {@code canFreeze} also lets one leather boot make any mob immune, and skeletons and zombies
     * spawn wearing it.
     */
    private static boolean immune(LivingEntity target) {
        boolean resists = target instanceof net.minecraft.world.entity.player.Player ? !target.canFreeze()
                : target.isSpectator() || target.getType().is(net.minecraft.tags.EntityTypeTags.FREEZE_IMMUNE_ENTITY_TYPES);
        return resists || target instanceof ServerPlayer player
                && !EclipseService.arePowersSuppressed(player)
                && PlayerAbilityService.getData(player).ability(ModAbilities.CRYOKINESIS_ID)
                .filter(progress -> progress.isUnlocked()).isPresent();
    }

    private static void slow(LivingEntity target, int amount) {
        var movement = target.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movement == null) return;
        movement.removeModifier(CHILL_SLOW);
        if (amount > 0) movement.addTransientModifier(new AttributeModifier(CHILL_SLOW,
                -Math.min(0.7, 0.15 + 0.5 * amount / target.getTicksRequiredToFreeze()),
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    private static boolean meltsCold(LivingEntity target) {
        return target.isInLava() || target.level().getBlockStatesIfLoaded(target.getBoundingBox().deflate(1.0E-3))
                .anyMatch(state -> state.is(net.minecraft.tags.BlockTags.FIRE));
    }

    /**
     * Cold puts a creeper's fuse out: a lit fuse (flint and steel) goes dark and the swell runs back by the cold
     * added, so one good pulse of Ice Blast undoes a creeper that has started to hiss. Freezing it solid undoes all of it.
     */
    static void coolFuse(LivingEntity target, int cold) {
        if (!(target instanceof net.minecraft.world.entity.monster.Creeper creeper)) return;
        var fuse = (com.jayptucker.heroesevolved.mixin.CreeperSwellAccess) creeper;
        boolean burning = creeper.isIgnited() || fuse.heroesEvolved$swell() > 0;
        if (burning) Stills.hissed(creeper);
        creeper.getEntityData().set(com.jayptucker.heroesevolved.mixin.CreeperSwellAccess.heroesEvolved$ignited(), false);
        if (cold >= fuse.heroesEvolved$swell()) com.jayptucker.heroesevolved.intro.Danger.rewind(creeper);
        else {
            fuse.heroesEvolved$setSwell(fuse.heroesEvolved$swell() - cold);
            creeper.setSwellDir(-1);
        }
        if (burning && creeper.level() instanceof ServerLevel level) {
            Vec3 center = creeper.getBoundingBox().getCenter();
            com.jayptucker.heroesevolved.network.SetPiecePayload.send(level, com.jayptucker.heroesevolved.styles.Piece.CRYO_QUENCH,
                    center, center, .8F, creeper);
            level.playSound(null, creeper.getX(), creeper.getY(), creeper.getZ(), SoundEvents.FIRE_EXTINGUISH,
                    SoundSource.HOSTILE, .7F, 1.4F);
        }
    }

    /**
     * Primed TNT caught in the cold: the fuse goes out and the block drops, whole, where it was. For Ice Blast's
     * stream; returns whether it was put out.
     */
    static boolean douse(net.minecraft.world.entity.item.PrimedTnt tnt) {
        if (!tnt.isAlive() || !(tnt.level() instanceof ServerLevel level)) return false;
        Vec3 at = tnt.position();
        tnt.discard();
        var block = new net.minecraft.world.entity.item.ItemEntity(level, at.x, at.y + .2, at.z,
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TNT));
        block.setDeltaMovement(Vec3.ZERO);
        level.addFreshEntity(block);
        Vec3 center = at.add(0, .5, 0);
        com.jayptucker.heroesevolved.network.SetPiecePayload.send(level, com.jayptucker.heroesevolved.styles.Piece.CRYO_QUENCH,
                center, center, 1, null);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .9F, 1.2F);
        return true;
    }

    public static boolean isApplyingColdDamage() { return coldDamageDepth > 0; }
    public static void coldHit(ServerPlayer caster, LivingEntity target, float damage) {
        coldDamageDepth++;
        try { target.hurt(caster.damageSources().playerAttack(caster), damage); }
        finally { coldDamageDepth--; }
    }

    public static boolean isDealingPowerDamage() { return coldDamageDepth > 0 || shatterDamageDepth > 0; }
    public static int frostAmount(LivingEntity target) {
        if (isFrozen(target)) return target.getTicksRequiredToFreeze();
        Chilled chilled = CHILLED.get(target.getUUID());
        return chilled == null ? target.getTicksFrozen() : chilled.amount;
    }
    public static int frostPercent(LivingEntity target) {
        return (int) Math.clamp(100.0 * frostAmount(target) / Math.max(1, target.getTicksRequiredToFreeze()), 0, 100);
    }
    /** Deliberate fractures keep physical-shatter reactions, without adding Cold Touch a second time. */
    public static void shatterHit(ServerPlayer caster, LivingEntity target, float damage) {
        shatterDamageDepth++;
        try { target.invulnerableTime = 0; target.hurt(caster.damageSources().playerAttack(caster), damage); }
        finally { shatterDamageDepth--; }
    }
    public static boolean struggle(ServerPlayer player) {
        Shell shell = SHELLS.get(player.getUUID());
        if (shell == null || !isFrozen(player) || !player.isAlive() || player.isSpectator()) return false;
        long now = player.level().getGameTime();
        if (now - shell.last < 4) return false;
        shell.last = now; shell.attempts++;
        int progress = Math.min(100, shell.attempts * 100 / shell.required);
        com.jayptucker.heroesevolved.network.CryoShellStatePayload.send(player, progress, true);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.GLASS_STEP, SoundSource.PLAYERS, .5F, .8F + progress * .006F);
        if (shell.attempts >= shell.required) releaseEntity(player);
        return true;
    }

    /** Moves somebody in the ice, ice and all. */
    static void carry(LivingEntity target, Vec3 at) {
        Frozen f = FROZEN.get(target.getUUID());
        if (f != null) FROZEN.put(target.getUUID(), new Frozen(target, at, f.until, f.casterId, f.dimension));
        target.setPos(at);
        target.hasImpulse = true;
    }

    public static boolean isFrozen(Entity entity) {
        if (FROZEN.isEmpty()) return false; // asked for every mob each tick (CryoEvents)
        Frozen frozen = FROZEN.get(entity.getUUID());
        return frozen != null && frozen.target == entity && entity.isAlive()
                && entity.level().dimension().equals(frozen.dimension)
                && entity.level().getGameTime() < frozen.until;
    }

    /** Pausing the full mob tick also stops attacks, brains, creeper fuses and spell windups. */
    public static boolean shouldPauseMob(Entity entity) { return entity instanceof Mob && isFrozen(entity); }
    public static void releaseEntity(Entity entity) {
        Frozen frozen = FROZEN.remove(entity.getUUID());
        if (frozen != null) thaw(frozen, false);
        Chilled chilled = CHILLED.remove(entity.getUUID());
        if (chilled != null) { slow(chilled.target, 0); chilled.target.setTicksFrozen(0); }
    }

    public static void syncTo(ServerPlayer viewer, Entity target) {
        Frozen frozen = FROZEN.get(target.getUUID());
        if (frozen != null && isFrozen(target)) {
            PacketDistributor.sendToPlayer(viewer, payload(frozen));
            Shell shell = SHELLS.get(target.getUUID());
            if (shell != null) PacketDistributor.sendToPlayer(viewer,
                    new com.jayptucker.heroesevolved.network.CryoShellStatePayload(target.getId(), shell.attempts * 100 / shell.required, true));
        }
    }

    private static FrozenEntityPayload payload(Frozen frozen) {
        return new FrozenEntityPayload(frozen.target.getId(), frozen.target.getUUID(),
                (int) Math.max(0, frozen.until - frozen.target.level().getGameTime()));
    }

    /**
     * Locks a creature inside a shell of ice. Bosses only chill: nothing
     * holds the Wither or the Ender Dragon for long.
     */
    public static boolean freezeSolid(LivingEntity target, int durationTicks, ServerPlayer caster) {
        if (caster != null && com.jayptucker.heroesevolved.amplify.Amplification.surged(caster)) durationTicks = durationTicks * 3 / 2;
        if (!(target.level() instanceof ServerLevel level) || !target.isAlive() || durationTicks <= 0 || immune(target)) return false;
        if (target.getType().is(Tags.EntityTypes.BOSSES) || !target.isAlive()) {
            chill(target, 100, caster);
            return false;
        }

        // The ice is enforced every tick (position, target, pathing) rather
        // than by switching off the mob's AI, which would be saved with the
        // mob if its chunk unloaded mid-freeze.
        if (caster != null) com.jayptucker.heroesevolved.expansion.FacilityService.technique(caster, target.blockPosition(), "cold");
        Frozen old = isFrozen(target) ? FROZEN.get(target.getUUID()) : null;
        if (target instanceof ServerPlayer && old == null
                && THAW_GRACE.getOrDefault(target.getUUID(), 0L) > level.getServer().overworld().getGameTime()) return false;
        if (target instanceof ServerPlayer) durationTicks = Math.min(60, durationTicks);
        Frozen state = new Frozen(target, old == null ? target.position() : old.lockedAt,
                old != null && target instanceof ServerPlayer ? old.until
                        : Math.max(old == null ? 0 : old.until, level.getGameTime() + Math.clamp(durationTicks, 1, 600)),
                caster == null ? null : caster.getUUID(), level.dimension());
        FROZEN.put(target.getUUID(), state);
        if (old != null) return true;
        if (target instanceof ServerPlayer frozenPlayer) {
            int tier = caster == null ? 1 : com.jayptucker.heroesevolved.mimicry.MimicryService.workingTier(caster, com.jayptucker.heroesevolved.ability.registry.ModAbilities.CRYOKINESIS_ID);
            SHELLS.put(target.getUUID(), new Shell(4 + Math.clamp(tier, 1, 5), level.getGameTime()));
            com.jayptucker.heroesevolved.network.CryoShellStatePayload.send(frozenPlayer, 0, true);
        }
        CHILLED.remove(target.getUUID());
        slow(target, 0);
        if (target instanceof Mob mob) {
            mob.setTarget(null);
            mob.getNavigation().stop();
        }
        coolFuse(target, Integer.MAX_VALUE);
        target.clearFire();
        target.setTicksFrozen(Math.max(160, target.getTicksRequiredToFreeze()));
        target.invulnerableTime = 0;
        target.setDeltaMovement(Vec3.ZERO);
        if (target instanceof ServerPlayer frozenPlayer)
            com.jayptucker.heroesevolved.pyro.PyroService.freezeFlames(frozenPlayer);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(target, payload(state));
        AbilityEffects.send(level, Kind.CRYO_FREEZE, target.position(),
                target.position().add(0, target.getBbHeight(), 0), target.getBbWidth());
        if (old != null) return true;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,
                        Blocks.PACKED_ICE.defaultBlockState()),
                target.getX(), target.getY() + target.getBbHeight() / 2, target.getZ(),
                30, target.getBbWidth() / 2, target.getBbHeight() / 2,
                target.getBbWidth() / 2, 0.05D);
        level.playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 1.0F, 0.6F);
        if (target instanceof ServerPlayer frozenPlayer) {
            ScreenTintPayload.send(frozenPlayer, 0x70B8E8FF, durationTicks,
                    ScreenTintPayload.Style.EDGE);
            frozenPlayer.displayClientMessage(Component.literal(
                    "You are frozen solid!").withStyle(ChatFormatting.AQUA), true);
        }
        return true;
    }

    /**
     * A blow against a frozen creature shatters its ice for extra damage.
     *
     * @return the damage to deal instead of {@code amount}, or {@code amount}
     *         unchanged if the target was not frozen
     */
    public static float onFrozenHit(LivingEntity target, float amount, boolean freezingDamage) {
        Frozen frozen = FROZEN.get(target.getUUID());
        if (frozen == null || !isFrozen(target) || freezingDamage || amount <= 0) {
            return amount;
        }
        // Somebody's still: what is in it is worth having, and hitting it isn't.
        if (Stills.holding(target) != null) return amount;

        thaw(frozen, true);
        FROZEN.remove(target.getUUID());
        return target instanceof ServerPlayer ? amount + Math.min(6, amount * .25F + 2) : amount * 1.5F + 4.0F;
    }

    private static void thaw(Frozen frozen, boolean shatter) {
        LivingEntity target = frozen.target;
        SHELLS.remove(target.getUUID());
        if (target instanceof ServerPlayer player)
            com.jayptucker.heroesevolved.network.CryoShellStatePayload.send(player, 0, false);
        target.setTicksFrozen(0);
        slow(target, 0);
        CHILLED.remove(target.getUUID());
        if (!(target.level() instanceof ServerLevel level)) {
            return;
        }
        if (target instanceof ServerPlayer) THAW_GRACE.put(target.getUUID(), level.getServer().overworld().getGameTime() + 40);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(target,
                new FrozenEntityPayload(target.getId(), target.getUUID(), 0));
        AbilityEffects.send(level, shatter ? Kind.CRYO_SHATTER : Kind.CRYO_CHILL,
                target.position(), target.position().add(0, target.getBbHeight(), 0), target.getBbWidth());
        if (shatter) {
            // The shatter itself (chips, a flash, the rim, falling snow) is CryoArt's CRYO_SHATTER: no particle burst.
            level.playSound(null, target.getX(), target.getY(), target.getZ(),
                    SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.2F, 0.7F);
        } else {
            level.sendParticles(ParticleTypes.DRIPPING_WATER, target.getX(),
                    target.getY() + target.getBbHeight(), target.getZ(),
                    8, 0.3D, 0.2D, 0.3D, 0.0D);
        }
    }

    /** Water's a road: it freezes under a cryokinetic as they run, and thaws when they've gone. */
    public static void rimeWalk(ServerPlayer player) {
        if (player.isShiftKeyDown() || player.isSpectator() || CryoRideService.isRiding(player)) {
            return;
        }
        BlockPos feet = player.blockPosition().below();
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-2, 0, -2), feet.offset(2, 0, 2))) {
            if (pos.distSqr(feet) <= 5) {
                TemporaryBlocks.freezeWater(player.serverLevel(), pos.immutable(), player);
            }
        }
    }

    /** The topmost sturdy block within a few blocks of a height. */
    public static BlockPos surfaceNear(ServerLevel level, BlockPos around, int depth) {
        for (int dy = depth; dy >= -depth; dy--) {
            BlockPos pos = around.above(dy);
            BlockState state = level.getBlockState(pos);
            BlockState above = level.getBlockState(pos.above());
            boolean groundOrWater = state.isFaceSturdy(level, pos, Direction.UP)
                    || state.is(Blocks.WATER);
            if (groundOrWater && (above.isAir() || above.canBeReplaced())
                    && !above.is(Blocks.WATER)) {
                return pos;
            }
        }
        return null;
    }

    public static void stopAll(ServerPlayer player) {
        CryoMoves.forget(player);
        ColdDomeService.stop(player);
        FROZEN.values().removeIf(frozen -> {
            if (frozen.target == player || player.getUUID().equals(frozen.casterId)) {
                thaw(frozen, false);
                return true;
            }
            return false;
        });
        CHILLED.values().removeIf(chilled -> {
            if (chilled.target == player || player.getUUID().equals(chilled.casterId)) {
                slow(chilled.target, 0);
                chilled.target.setTicksFrozen(0);
                return true;
            }
            return false;
        });
    }

    public static void tick(MinecraftServer server) {
        THAW_GRACE.values().removeIf(until -> until <= server.overworld().getGameTime());
        ColdDomeService.tick(server);
        CryoMoves.tick(server);

        Iterator<Chilled> chilled = CHILLED.values().iterator();
        while (chilled.hasNext()) {
            Chilled entry = chilled.next();
            LivingEntity target = entry.target;
            if (!target.isAlive() || target.isRemoved() || immune(target)
                    || !target.level().dimension().equals(entry.dimension)) {
                slow(target, 0);
                target.setTicksFrozen(0);
                chilled.remove();
                continue;
            }
            long now = target.level().getGameTime();
            if (target.isOnFire()) {
                // Lava, a fire block or a burning player's own flames melt the cold at once. Anything else burning on a
                // creature (a skeleton or zombie in daylight, a flaming arrow) is put out by it at a little cost: the
                // sun used to wipe the cold every tick, so undead in daylight could never be frozen.
                if (target instanceof net.minecraft.world.entity.player.Player || meltsCold(target)) entry.amount = 0;
                else {
                    target.clearFire();
                    entry.amount = Math.max(0, entry.amount - 2);
                }
            } else if (now - entry.lastApplied > 40) entry.amount = Math.max(0, entry.amount - 3);
            // A chilled creeper's fuse won't catch, even lit again: its swell only runs down while the cold lasts.
            if (entry.amount > 0 && target instanceof net.minecraft.world.entity.monster.Creeper creeper) {
                creeper.getEntityData().set(com.jayptucker.heroesevolved.mixin.CreeperSwellAccess.heroesEvolved$ignited(), false);
                creeper.setSwellDir(-1);
            }
            target.setTicksFrozen(entry.amount);
            if (entry.amount == 0) {
                slow(target, 0);
                chilled.remove();
            } else if (now % 10 == 0) {
                slow(target, entry.amount);
                AbilityEffects.send((ServerLevel) target.level(), Kind.CRYO_CHILL, target.position(),
                        target.position().add(0, target.getBbHeight(), 0), target.getBbWidth());
            }
        }

        Iterator<Frozen> frozen = FROZEN.values().iterator();
        while (frozen.hasNext()) {
            Frozen entry = frozen.next();
            LivingEntity target = entry.target;
            long now = target.level().getGameTime();
            if (!target.isAlive() || target.isRemoved() || now >= entry.until || target.isOnFire() || immune(target)
                    || !target.level().dimension().equals(entry.dimension)) {
                thaw(entry, false);
                frozen.remove();
                continue;
            }
            // Held in place inside the ice, shivering under the frost.
            target.setTicksFrozen(Math.max(target.getTicksFrozen(), 160));
            target.setDeltaMovement(Vec3.ZERO);
            target.fallDistance = 0;
            if (target instanceof Mob mob) {
                mob.setTarget(null);
                mob.getNavigation().stop();
            }
            if (target instanceof ServerPlayer player) {
                if (player.position().distanceToSqr(entry.lockedAt) > 0.04D) {
                    player.teleportTo(entry.lockedAt.x, entry.lockedAt.y, entry.lockedAt.z);
                }
            } else if (target.position().distanceToSqr(entry.lockedAt) > 0.04D) {
                target.teleportTo(entry.lockedAt.x, entry.lockedAt.y, entry.lockedAt.z);
            }
            if (now % 20 == 0) PacketDistributor.sendToPlayersTrackingEntityAndSelf(target, payload(entry));
            if (now % 6 == 0 && target.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(),
                        target.getY() + target.getBbHeight() / 2, target.getZ(),
                        2, target.getBbWidth() / 2, target.getBbHeight() / 2,
                        target.getBbWidth() / 2, 0.0D);
            }
        }
        publishVoices();
    }

    /** Tells the voice chat whose mouths are in the ice ({@link IcedVoice}); it never reads entities itself. */
    private static void publishVoices() {
        List<UUID> inIce = new ArrayList<>();
        for (Frozen entry : FROZEN.values())
            if (entry.target instanceof ServerPlayer && isFrozen(entry.target)) inIce.add(entry.target.getUUID());
        IcedVoice.publish(inIce);
    }

    public static void clear() {
        IcedVoice.clear();
        CryoMoves.clear();
        ColdDomeService.clear();
        List.copyOf(FROZEN.values()).forEach(entry -> thaw(entry, false));
        FROZEN.clear();
        for (Chilled entry : CHILLED.values()) {
            slow(entry.target, 0);
            entry.target.setTicksFrozen(0);
        }
        CHILLED.clear();
        coldDamageDepth = shatterDamageDepth = 0;
        SHELLS.clear();
        THAW_GRACE.clear();
    }

    private record Frozen(
            LivingEntity target,
            Vec3 lockedAt,
            long until,
            UUID casterId,
            ResourceKey<Level> dimension
    ) {
    }

    private static final class Chilled {
        final LivingEntity target;
        int amount;
        final long lastApplied;
        final UUID casterId;
        final ResourceKey<Level> dimension;
        Chilled(LivingEntity target, int amount, long lastApplied, UUID casterId) {
            this.target = target; this.amount = amount; this.lastApplied = lastApplied;
            this.casterId = casterId; this.dimension = target.level().dimension();
        }
    }


}

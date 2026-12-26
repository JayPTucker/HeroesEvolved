package com.jayptucker.heroesevolved.ability.service;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.hydro.HydroService;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.pyro.PyroGeometry;
import com.jayptucker.heroesevolved.pyro.PyroService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The elements' own limits. In the Nether ({@link #dried}) Hydrokinesis's water is never more than a little and boils if it is left lying
 * ({@code hydro/Waters}); rain only halves Pyrokinesis's fire, and nothing it puts out stays dark in it ({@code pyro/Embers}). Also what
 * a fast body's wind and a loud noise do to flames and glass.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Elements {

    private Elements() {}

    /** How fast a body must go, blocks a tick, for its wind to put fire out (a vanilla sprint is under 0.3). */
    public static final double RUSH = .4;

    /**
     * Wind puts fire out: fire blocks in {@code box} are blown out with a hiss and a puff of smoke, at most
     * {@code limit} a call, where {@code owner} may change blocks. A speedster's run, a flier's rush, a Cyclone and a
     * tornado all ask here (Trello, November 2026). Returns how many went out.
     */
    public static int blowOut(ServerPlayer owner, ServerLevel level, AABB box, int limit) {
        int out = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (out >= limit) break;
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(BlockTags.FIRE)) continue;
            // The break event is posted only here, at a real fire about to go out.
            if (!com.jayptucker.heroesevolved.effects.WorldMutationPolicy.canEdit(owner, level, pos) || !level.removeBlock(pos, false)) continue;
            if (out++ == 0) level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .5F, 1.6F);
            level.sendParticles(ParticleTypes.SMOKE, pos.getX() + .5, pos.getY() + .3, pos.getZ() + .5, 4, .25, .15, .25, .03);
        }
        return out;
    }

    /**
     * A shock in the air shatters the glass round it: blocks and panes within {@code radius} of {@code center}, nearest
     * first, at most {@code limit}, where {@code owner} may change blocks. Nothing drops. Flight's sonic boom asks here
     * (Trello, November 2026). Returns how many broke.
     */
    public static int shatterGlass(ServerPlayer owner, ServerLevel level, Vec3 center, double radius, int limit) {
        java.util.List<BlockPos> glass = new java.util.ArrayList<>();
        BlockPos middle = BlockPos.containing(center);
        int r = (int) Math.ceil(radius);
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -r, -r), middle.offset(r, r, r))) {
            if (pos.getCenter().distanceToSqr(center) > radius * radius || !level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            if (state.is(net.neoforged.neoforge.common.Tags.Blocks.GLASS_BLOCKS)
                    || state.is(net.neoforged.neoforge.common.Tags.Blocks.GLASS_PANES)) glass.add(pos.immutable());
        }
        glass.sort(java.util.Comparator.comparingDouble(pos -> pos.getCenter().distanceToSqr(center)));
        int broke = 0;
        for (BlockPos pos : glass) {
            if (broke >= limit) break;
            // The break event is posted only here, at a real pane about to shatter.
            if (com.jayptucker.heroesevolved.effects.WorldMutationPolicy.canEdit(owner, level, pos)
                    && level.destroyBlock(pos, false, owner)) broke++;
        }
        return broke;
    }

    /** The ground under a ring of wind round {@code center}, {@code radius} out: what a Cyclone or tornado blows out. */
    public static AABB groundRing(Vec3 center, double radius) {
        return new AABB(center.x - radius, center.y - 2, center.z - radius, center.x + radius, center.y + 3, center.z + radius);
    }

    /**
     * A body rushing from {@code from} to {@code to} in one tick: fast enough ({@link #RUSH}), its wind blows out the
     * fire it passes through, and the flames that fire lit on it. Speedsters running and fliers flying call it every tick.
     */
    public static void rush(ServerPlayer player, Vec3 from, Vec3 to) {
        double distance = to.subtract(from).horizontalDistance();
        if (distance < RUSH || distance > 16 || player.level() != player.serverLevel()) return;
        AABB body = player.getBoundingBox();
        AABB path = body.move(from.subtract(player.position())).minmax(body.move(to.subtract(player.position()))).inflate(.5, 0, .5);
        if (blowOut(player, player.serverLevel(), path, 8) > 0) player.clearFire();
    }

    /** The Nether (any ultra-warm dimension) boils water off before it can be gathered. */
    public static boolean dried(Entity entity) { return entity.level().dimensionType().ultraWarm(); }

    /** Rain falling on this body, at the feet or the head, as vanilla's own "in rain" test asks. */
    public static boolean doused(Entity entity) {
        Level level = entity.level();
        return level.isRainingAt(entity.blockPosition())
                || level.isRainingAt(BlockPos.containing(entity.getX(), entity.getBoundingBox().maxY, entity.getZ()));
    }

    /** Rain falling on this point (a phoenix, a falling sun). */
    public static boolean raining(Level level, Vec3 at) { return level.isRainingAt(BlockPos.containing(at)); }

    /** The power this player is working: their own awakened one, or the one an empath channels or an absorber holds. */
    public static ResourceLocation power(ServerPlayer player) {
        var own = PlayerAbilityService.getData(player).assignedPower();
        if (own.isEmpty() || !own.get().getValue().isUnlocked()) return null;
        if (MimicryService.borrower(player)) return MimicryService.channel(player);
        return own.get().getKey();
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
                // The rewind lock (PowerRules.rewinding) must not outlive the world: in one game session the next world's player
        // has the same id (its clear() was never called before December 2026).
        PowerRules.clear();
    }
}

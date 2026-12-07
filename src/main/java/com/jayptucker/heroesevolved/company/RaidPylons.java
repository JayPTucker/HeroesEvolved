package com.jayptucker.heroesevolved.company;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.dampener.AbilityDampenerBlockEntity;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.company.CompanyGeometry.PYLON_HITS;

/**
 * The pylons a raid's field techs set down ({@link FieldTech}). They are the raid's, not the world's: taken away when it
 * ends (and by the pylon itself if it finds no live raid owns it, after a restart), broken by {@link CompanyGeometry#PYLON_HITS}
 * of a player's bullets or arrows, and spent when they break any way at all, so what drops is an empty pylon.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class RaidPylons {
    private record Key(ResourceKey<Level> level, BlockPos pos) {}

    private static final Map<Key, Raid> OWNED = new HashMap<>();
    private static final Map<Key, Integer> HITS = new HashMap<>();

    private RaidPylons() {}

    static void add(ServerLevel level, BlockPos pos, Raid raid) { OWNED.put(new Key(level.dimension(), pos.immutable()), raid); }

    /** Whether a live raid owns the pylon at {@code pos}. */
    public static boolean owned(Level level, BlockPos pos) {
        Raid raid = OWNED.get(new Key(level.dimension(), pos));
        return raid != null && !raid.over();
    }

    /** The pylons {@code raid} has standing. */
    public static List<BlockPos> of(Raid raid) {
        List<BlockPos> out = new ArrayList<>();
        for (var e : OWNED.entrySet()) if (e.getValue() == raid) out.add(e.getKey().pos());
        return out;
    }

    /** Takes {@code raid}'s pylons away (it is over). */
    static void clear(Raid raid) {
        for (var e : List.copyOf(OWNED.entrySet())) {
            if (e.getValue() != raid) continue;
            OWNED.remove(e.getKey());
            HITS.remove(e.getKey());
            ServerLevel level = raid.level.getServer().getLevel(e.getKey().level());
            if (level != null) take(level, e.getKey().pos());
        }
    }

    /** Takes the pylon at {@code pos} away, nothing dropped (its raid is over or gone). */
    public static void take(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(ModBlocks.ABILITY_DAMPENER.get())) return;
        level.removeBlock(pos, false);
        level.sendParticles(ParticleTypes.SMOKE, pos.getX() + .5, pos.getY() + .6, pos.getZ() + .5, 6, .2, .3, .2, .01);
    }

    /** A player's bullet or arrow struck the block at {@code pos}: a pylon of a raid takes the hit, and breaks on the last. */
    public static boolean shot(ServerLevel level, BlockPos pos, @Nullable Entity by) {
        Key key = new Key(level.dimension(), pos);
        if (!(by instanceof Player) || !owned(level, pos)) return false;
        int hits = HITS.merge(key, 1, Integer::sum);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + .5, pos.getY() + .7, pos.getZ() + .5, 8, .25, .3, .25, .1);
        level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, .35F, 1.6F + hits * .1F);
        if (hits >= PYLON_HITS) {
            spend(level, pos);
            level.destroyBlock(pos, true, by);
        }
        return true;
    }

    /** Empties a raid's pylon at {@code pos}, so breaking it drops an empty one; forgets it. */
    private static void spend(ServerLevel level, BlockPos pos) {
        Key key = new Key(level.dimension(), pos);
        if (OWNED.remove(key) == null) return;
        HITS.remove(key);
        if (level.getBlockEntity(pos) instanceof AbilityDampenerBlockEntity field) field.fill(-field.stored());
    }

    @SubscribeEvent
    public static void broken(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level && owned(level, event.getPos())) spend(level, event.getPos());
    }

    @SubscribeEvent
    public static void blown(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level)
            for (BlockPos pos : event.getAffectedBlocks()) if (owned(level, pos)) spend(level, pos);
    }

    @SubscribeEvent
    public static void arrow(ProjectileImpactEvent event) {
        if (event.getRayTraceResult() instanceof BlockHitResult hit && event.getEntity().level() instanceof ServerLevel level
                && !com.jayptucker.heroesevolved.weapons.PowerWeapons.isBullet(event.getEntity()))
            shot(level, hit.getBlockPos(), event.getEntity() instanceof net.minecraft.world.entity.projectile.Projectile p ? p.getOwner() : null);
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) {
        OWNED.clear();
        HITS.clear();
    }
}

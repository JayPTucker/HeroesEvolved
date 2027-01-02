package com.jayptucker.heroesevolved.meteor;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.data.EclipseCalendar;
import com.jayptucker.heroesevolved.village.VillageIncidents;
import com.jayptucker.heroesevolved.village.Villages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Where a meteor comes down: near a player, in the open, in the sea, or on a village. Only an admin sends one now ({@link MeteorCommands},
 * the admin menu's Falling meteors). The old world's nights of falling stars, which used all of it, went with Volume One
 * (docs/volume-one/starfall.md).
 */
public final class MeteorFalls {

    /** Where a great meteor comes down. */
    public enum Target { VILLAGE, WILD, SEA }

    private MeteorFalls() {}

    /** Where a great meteor goes for a roll in [0, 1): a village, then the sea, then the open ({@link MeteorGeometry#VILLAGE_SHARE}). */
    public static Target roll(double roll) {
        if (roll < MeteorGeometry.VILLAGE_SHARE) return Target.VILLAGE;
        return roll < MeteorGeometry.VILLAGE_SHARE + MeteorGeometry.SEA_SHARE ? Target.SEA : Target.WILD;
    }

    /**
     * Brings a great meteor down at {@code target} near a random player at the keys ({@code events/Afk}). A village with nobody near enough, or a sea with
     * none in reach, falls back to the open. Says where (for admins and the log); null if there was nowhere at all.
     */
    public static String great(MinecraftServer server, Target target) {
        ServerLevel level = server.overworld();
        if (target == Target.VILLAGE && VillageIncidents.request(server, VillageIncidents.Kind.METEOR)) return "a village near a player";
        List<ServerPlayer> players = new ArrayList<>(level.players().stream().filter(p -> !p.isSpectator() && com.jayptucker.heroesevolved.events.Afk.here(p)).toList());
        Collections.shuffle(players, new java.util.Random(level.random.nextLong()));
        int ticks = HeroesEvolvedConfig.COMMON.meteorGreatTicks.get();
        if (target == Target.SEA) for (ServerPlayer p : players) {
            Meteor m = sea(p, MeteorGeometry.SEA_WIDE, ticks);
            if (m != null) return "the sea near " + p.getGameProfile().getName() + " at " + BlockPos.containing(m.land()).toShortString();
        }
        for (ServerPlayer p : players) {
            Meteor m = wild(p, ticks);
            if (m != null) return (m.bell != null ? "a village" : "the open") + " near " + p.getGameProfile().getName()
                    + " at " + BlockPos.containing(m.land()).toShortString();
        }
        return null;
    }

    /**
     * A great meteor on dry ground {@link MeteorGeometry#WILD_NEAREST} to {@link MeteorGeometry#WILD_FURTHEST} blocks
     * from {@code p}, wherever that is: a field, a forest, a player's house (no home protection). If it happens to be a
     * village, the village is told. Null if no loaded dry ground was found.
     */
    public static Meteor wild(ServerPlayer p, int ticks) {
        ServerLevel level = p.serverLevel();
        for (int tries = 0; tries < 16; tries++) {
            BlockPos top = dry(level, pick(level.random, p.position(), MeteorGeometry.WILD_NEAREST, MeteorGeometry.WILD_FURTHEST));
            if (top == null) continue;
            BlockPos bell = Villages.hasBell(level, top) ? Villages.bell(level, top) : null;
            return Meteors.drop(level, Vec3.atBottomCenterOf(top), true, ticks, level.random.nextDouble() * Math.PI * 2, bell);
        }
        return null;
    }

    /**
     * A great meteor into open water {@link MeteorGeometry#WILD_NEAREST} to {@link MeteorGeometry#WILD_FURTHEST} blocks from
     * {@code p}: at least {@link MeteorGeometry#SEA_DEPTH} deep, with water {@code wide} blocks out on all four sides (so a
     * pond doesn't count). Null if there is none in reach.
     */
    public static Meteor sea(ServerPlayer p, int wide, int ticks) {
        ServerLevel level = p.serverLevel();
        for (int tries = 0; tries < 32; tries++) {
            BlockPos top = water(level, pick(level.random, p.position(), MeteorGeometry.WILD_NEAREST, MeteorGeometry.WILD_FURTHEST), wide);
            if (top == null) continue;
            return Meteors.greatAt(level, Vec3.atBottomCenterOf(top), ticks);
        }
        return null;
    }

    /** Where a great meteor in the open could come down in {@code column}: its surface, if loaded and dry; else null. */
    public static BlockPos dry(ServerLevel level, BlockPos column) {
        BlockPos top = surface(level, column);
        return top == null || !level.getFluidState(top.below()).isEmpty() || !level.getFluidState(top).isEmpty() ? null : top;
    }

    /** Where a great meteor into the sea could come down in {@code column}: its surface, if loaded and {@link #open}; else null. */
    public static BlockPos water(ServerLevel level, BlockPos column, int wide) {
        BlockPos top = surface(level, column);
        return top == null || !open(level, top, wide) ? null : top;
    }

    /** Whether the surface {@code top} is deep water with water {@code wide} out on all four sides. */
    public static boolean open(ServerLevel level, BlockPos top, int wide) {
        for (int d = 1; d <= MeteorGeometry.SEA_DEPTH; d++)
            if (!level.getFluidState(top.below(d)).is(FluidTags.WATER)) return false;
        for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos out = top.relative(dir, wide);
            if (!level.hasChunkAt(out)) return false;
            BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, out);
            if (!level.getFluidState(surface.below()).is(FluidTags.WATER)) return false;
        }
        return true;
    }

    /** A random column {@code nearest} to {@code furthest} blocks from {@code from} (its y is 0). */
    public static BlockPos pick(net.minecraft.util.RandomSource random, Vec3 from, double nearest, double furthest) {
        double a = random.nextDouble() * Math.PI * 2;
        double d = nearest + random.nextDouble() * (furthest - nearest);
        return BlockPos.containing(from.x + Math.cos(a) * d, 0, from.z + Math.sin(a) * d);
    }

    /** The surface of {@code column} (what is there, water included); null if it isn't loaded. */
    private static BlockPos surface(ServerLevel level, BlockPos column) {
        return level.hasChunkAt(column) ? level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column) : null;
    }

    /**
     * A falling star near {@code p}: between {@link MeteorGeometry#NEAREST} and {@link MeteorGeometry#FURTHEST} blocks off,
     * on whatever is there: ground, a roof, a lake or the sea (it splashes down and boils off). Null if nothing there is loaded.
     */
    public static Meteor near(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        for (int tries = 0; tries < 8; tries++) {
            BlockPos top = surface(level, pick(level.random, p.position(), MeteorGeometry.NEAREST, MeteorGeometry.FURTHEST));
            if (top != null) return Meteors.drop(level, Vec3.atBottomCenterOf(top));
        }
        return null;
    }

}

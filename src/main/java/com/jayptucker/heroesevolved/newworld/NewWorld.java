package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.endgame.EndData;
import com.jayptucker.heroesevolved.endgame.hole.HoleData;
import it.unimi.dsi.fastutil.HashCommon;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.EndPodiumFeature;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The new world (2.0; docs/the-new-world.md): a world of its own in the same save, with its own Nether and End, that
 * everyone the black hole takes comes down into. The one place that answers what it is: which dimensions are its, its own
 * seed (so it is not the old map again), where its portals lead, that nobody who crossed goes back, where they wake up
 * after dying, and that a night slept through there passes for everyone. The crossing itself is {@link Crossing}; the
 * fall and the strike, {@link Landfall}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class NewWorld {
    private NewWorld() {}

    public static final ResourceKey<Level> WORLD = key("new_world"), NETHER = key("new_nether"), END = key("new_end");

    /** Structure sets kept out of the new world's generation: villages, and the old world's ruins (one tag, one place). */
    public static final TagKey<StructureSet> LEFT_OUT = TagKey.create(Registries.STRUCTURE_SET,
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "left_out_of_new_world"));
    /** Structure sets no other world plans: its towns. */
    public static final TagKey<StructureSet> ONLY_HERE = TagKey.create(Registries.STRUCTURE_SET,
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "only_in_new_world"));

    private static ResourceKey<Level> key(String path) {
        return ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, path));
    }

    // ------------------------------------------------------------------
    // The questions
    // ------------------------------------------------------------------

    /** Whether {@code dimension} is the new world or its own Nether or End. */
    public static boolean is(@Nullable ResourceKey<Level> dimension) { return WORLD.equals(dimension) || NETHER.equals(dimension) || END.equals(dimension); }

    public static boolean is(Level level) { return is(level.dimension()); }

    /** Whether {@code dimension} is the old world or its own Nether or End: where nobody who crossed goes back to. */
    public static boolean old(@Nullable ResourceKey<Level> dimension) { return Level.OVERWORLD.equals(dimension) || Level.NETHER.equals(dimension) || Level.END.equals(dimension); }

    /** The new world itself, or null on a server whose data has no such dimension (a broken pack). */
    public static @Nullable ServerLevel world(MinecraftServer server) { return server.getLevel(WORLD); }

    /**
     * The seed a level's land is made from ({@code ServerLevelSeedMixin}): the world's own for every dimension but the new
     * world's three, which mix it with a salt of their own, so the same seed doesn't give the old map again.
     */
    public static long seed(ResourceKey<Level> dimension, long seed) {
        if (!is(dimension)) return seed;
        Long fixed = NewWorldGen.fixedSeed(); // the config file's own seed, if it sets one
        return fixed != null ? fixed : HashCommon.murmurHash3(seed ^ 0x2D5EED0FC0FFEEL);
    }

    /** Whether {@code p} has crossed into the new world. */
    public static boolean crossed(ServerPlayer p) { return p.getServer() != null && NewWorldData.get(p.getServer()).has(p.getUUID()); }

    /**
     * Whether {@code p} may not be given one of the old powers (asked by {@code PlayerAbilityService} before any power is
     * claimed): everyone who crossed, and, while Volume One isn't told ({@code story/VolumeOne}), everyone. The console can lift it for testing.
     */
    public static boolean barred(ServerPlayer p, net.minecraft.resources.ResourceLocation power) {
        // The new world's own powers are what waits for them there.
        return !com.jayptucker.heroesevolved.newpower.NewPowers.is(power) && barred(p);
    }
    public static boolean barred(ServerPlayer p) {
        if (p.getServer() == null) return false;
        NewWorldData data = NewWorldData.get(p.getServer());
        return (data.has(p.getUUID()) || !com.jayptucker.heroesevolved.story.VolumeOne.told()) && !data.oldPowers();
    }

    /** Whether someone joining for the first time comes down into the new world instead of starting in the old one. */
    public static boolean newcomersFall(MinecraftServer server) {
        return world(server) != null && (HoleData.get(server).open() || EndData.get(server).completed || NewWorldData.get(server).any());
    }

    /** Whether {@code p} has never played on this server before (no time on the clock in their own statistics). */
    public static boolean fresh(ServerPlayer p) { return p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) < 20; }

    // ------------------------------------------------------------------
    // Where you are sent
    // ------------------------------------------------------------------

    /** Players our own code is moving between worlds this moment (the guard lets them through). */
    private static final Set<UUID> MOVING = new HashSet<>();

    /** Runs {@code move} with {@code p} let through the guard on going back. */
    public static void moving(ServerPlayer p, Runnable move) {
        MOVING.add(p.getUUID());
        try { move.run(); } finally { MOVING.remove(p.getUUID()); }
    }

    /**
     * Where someone who crossed wakes when they have nowhere of their own in the new world (no bed or anchor there): on
     * the ground at the spot they first struck, or the new world's middle.
     */
    public static DimensionTransition home(ServerPlayer p, boolean missing, DimensionTransition.PostDimensionTransition after) {
        ServerLevel world = world(p.getServer());
        NewWorldData.Crossed c = NewWorldData.get(p.getServer()).crossed(p.getUUID());
        BlockPos column = c != null ? c.landing() : BlockPos.ZERO;
        return new DimensionTransition(world, ground(world, column), Vec3.ZERO, p.getYRot(), 0, missing, after);
    }

    /** Standing room on the ground at {@code column} in {@code level}. */
    public static Vec3 ground(ServerLevel level, BlockPos column) {
        level.getChunk(column);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
        return new Vec3(column.getX() + .5, Math.max(y, level.getMinBuildHeight() + 1), column.getZ() + .5);
    }

    /** Sends {@code p} to their place in the new world now (an old world they reached some other way, the console). */
    public static void sendHome(ServerPlayer p) {
        DimensionTransition to = p.findRespawnPositionAndUseSpawnBlock(false, DimensionTransition.DO_NOTHING);
        if (!is(to.newLevel().dimension())) to = home(p, false, DimensionTransition.DO_NOTHING);
        DimensionTransition go = to;
        moving(p, () -> { p.changeDimension(go); if (p.level() == go.newLevel()) p.absMoveTo(go.pos().x, go.pos().y, go.pos().z); });
    }

    /** Ticks a refused trip back was last told, per player, so the line isn't said every tick a portal is stood in. */
    private static final Map<UUID, Long> TOLD = new HashMap<>();

    /**
     * Nobody who crossed goes back (docs/2.0-plan.md, "Nobody can return to the old world in 2.0"): any trip of theirs to
     * the old world or its Nether or End is refused, whatever opened it (a portal, a power, another mod), and if they are
     * somewhere else entirely (another mod's dimension) they are sent to their place in the new world instead. Creative and
     * spectator players, and our own moves, go where they like.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void travel(EntityTravelToDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !old(event.getDimension()) || MOVING.contains(p.getUUID())) return;
        if (p.isCreative() || p.isSpectator() || !crossed(p)) return;
        event.setCanceled(true);
        long now = p.level().getGameTime();
        Long told = TOLD.get(p.getUUID());
        if (told == null || now - told > 100) {
            TOLD.put(p.getUUID(), now);
            p.sendSystemMessage(Component.translatable("newworld.heroesevolved.no_return").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
        if (!is(p.level().dimension()) && p.getServer() != null) p.getServer().tell(new net.minecraft.server.TickTask(p.getServer().getTickCount() + 1, () -> {
            if (!p.hasDisconnected() && !is(p.level().dimension())) sendHome(p);
        }));
    }

    /** Someone who crossed and has nowhere of their own in the new world wakes where they struck it, not in the old world. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void respawn(PlayerRespawnPositionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !crossed(p) || world(p.getServer()) == null) return;
        DimensionTransition to = event.getDimensionTransition();
        if (is(to.newLevel().dimension())) return;
        event.setDimensionTransition(home(p, to.missingRespawnBlock(), to.postDimensionTransition()));
    }

    /**
     * A night slept through in the new world passes for everyone. Its days are the old world's (one clock for the save),
     * and the level a night is slept in can only move its own, so the old world's is moved here.
     */
    @SubscribeEvent
    public static void slept(SleepFinishedTimeEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !is(level)) return;
        ServerLevel overworld = level.getServer().overworld();
        overworld.setDayTime(event.getNewTime());
        if (overworld.isRaining()) overworld.setWeatherParameters(0, 0, false, false);
    }

    /**
     * {@code comer} is about to open their eyes in the new world's sky (the user, December 21, 2026: "see the sunny sky as
     * they fall"): if it is night there, or raining, it becomes the next morning, as if slept through. Only when nobody is
     * there to have their day changed: everyone else online is in the black hole too, or falling. No Eclipse either: one
     * due that day comes the next. A world whose days are stopped is left alone.
     */
    static void sunny(ServerPlayer comer) {
        MinecraftServer server = comer.getServer();
        ServerLevel overworld = server.overworld();
        if (!overworld.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT)) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers())
            if (p != comer && !Beginning.held(p) && !com.jayptucker.heroesevolved.endgame.hole.BlackHole.held(p) && !Landfall.falling(p)) return;
        long day = overworld.getDayTime(), then = NewWorldGeometry.sunny(day, overworld.isRaining() || overworld.getLevelData().isRaining());
        if (then != day) overworld.setDayTime(then);
        com.jayptucker.heroesevolved.events.EclipseService.clearSky(server, day);
        if (then == day) return;
        // Dry from the first look: a change of weather fades in over seconds, in each level of its own.
        if (overworld.isRaining() || overworld.getLevelData().isRaining()) overworld.setWeatherParameters(0, 0, false, false);
        for (ServerLevel level : new ServerLevel[]{overworld, world(server)}) if (level != null) { level.setRainLevel(0); level.setThunderLevel(0); }
    }

    /** Coming into the new End for the first time: its way out is set down (it has no Dragon of its own yet). */
    @SubscribeEvent
    public static void arrived(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && END.equals(event.getTo()) && p.level() instanceof ServerLevel end) podium(end);
    }

    /**
     * The new End's exit portal, lit, on its island's middle, as the vanilla End's Dragon leaves when it dies: until 2.0
     * brings its own Dragon fight there, it is the way back to the new world.
     */
    public static void podium(ServerLevel end) {
        NewWorldData data = NewWorldData.get(end.getServer());
        if (data.podium()) return;
        end.getChunk(0, 0);
        BlockPos at = end.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, EndPodiumFeature.getLocation(BlockPos.ZERO)).below();
        while (end.getBlockState(at).is(net.minecraft.world.level.block.Blocks.BEDROCK) && at.getY() > end.getSeaLevel()) at = at.below();
        if (at.getY() < end.getMinBuildHeight() + 4) at = new BlockPos(0, 64, 0);
        new EndPodiumFeature(true).place(FeatureConfiguration.NONE, end, end.getChunkSource().getGenerator(), RandomSource.create(), at);
        data.podium(true);
        HeroesEvolved.LOGGER.info("The new End's way out is set down at {}", at);
    }

    /** Where a portal in one of the new world's dimensions leads, by kind: the Nether pair, and the End pair. */
    public static @Nullable ResourceKey<Level> netherPortalTo(ResourceKey<Level> from) {
        if (WORLD.equals(from)) return NETHER;
        if (NETHER.equals(from)) return WORLD;
        return null;
    }

    /** Whether a dimension's Nether portals may be lit: the new world and its Nether, as the old world and its Nether. */
    public static boolean litPortals(Level level) { return WORLD.equals(level.dimension()) || NETHER.equals(level.dimension()); }

    /**
     * Where the End portal in a new-world dimension leads {@code entity} ({@code EndPortalRouteMixin}): from the new world to
     * its End's platform; from its End, a player to where they wake in the new world and anything else to its middle.
     * Null for a portal in any other dimension (vanilla's own rule).
     */
    public static @Nullable DimensionTransition endPortal(ServerLevel from, Entity entity) {
        MinecraftServer server = from.getServer();
        if (WORLD.equals(from.dimension())) {
            ServerLevel end = server.getLevel(END);
            if (end == null) return null;
            Vec3 at = ServerLevel.END_SPAWN_POINT.getBottomCenter();
            net.minecraft.world.level.levelgen.feature.EndPlatformFeature.createEndPlatform(end, BlockPos.containing(at).below(), true);
            if (entity instanceof ServerPlayer) at = at.subtract(0, 1, 0);
            return new DimensionTransition(end, at, entity.getDeltaMovement(), net.minecraft.core.Direction.WEST.toYRot(), entity.getXRot(),
                    DimensionTransition.PLAY_PORTAL_SOUND.then(DimensionTransition.PLACE_PORTAL_TICKET));
        }
        if (END.equals(from.dimension())) {
            ServerLevel world = world(server);
            if (world == null) return null;
            if (entity instanceof ServerPlayer p) {
                DimensionTransition to = p.findRespawnPositionAndUseSpawnBlock(false, DimensionTransition.DO_NOTHING);
                return is(to.newLevel().dimension()) ? to : home(p, false, DimensionTransition.DO_NOTHING);
            }
            Vec3 at = ground(world, BlockPos.ZERO);
            return new DimensionTransition(world, at, entity.getDeltaMovement(), entity.getYRot(), entity.getXRot(),
                    DimensionTransition.PLAY_PORTAL_SOUND.then(DimensionTransition.PLACE_PORTAL_TICKET));
        }
        return null;
    }

    /**
     * Someone joining for the first time after the End was won comes down into the new world with nothing (the plan:
     * "Someone who joins after the old world's End fight is won spawns in the new world"), before the old world's waking
     * in the bunker can begin for them.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void join(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.getServer() == null || Beginning.join(p)) return;
        if (crossed(p) || !fresh(p) || !newcomersFall(p.getServer()) || HoleData.get(p.getServer()).holds(p.getUUID())) return;
        Crossing.newcomer(p);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { TOLD.remove(event.getEntity().getUUID()); }

    /** Saved on the player once they've been told why their ender chest is empty here. */
    private static final String ENDER_TOLD = "heroesevolved:new_world_ender_told";

    /**
     * The first time someone who crossed with things in their ender chest opens one in the new world, a line says where
     * those things are (kept with the record of their crossing, for the way back).
     */
    @SubscribeEvent
    public static void enderChest(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !is(p.level())) return;
        if (!p.level().getBlockState(event.getPos()).is(net.minecraft.world.level.block.Blocks.ENDER_CHEST)) return;
        if (com.jayptucker.heroesevolved.data.LifelongFlags.has(p, ENDER_TOLD)) return;
        NewWorldData.Crossed c = NewWorldData.get(p.getServer()).crossed(p.getUUID());
        if (c == null || c.enderChest().isEmpty()) return;
        com.jayptucker.heroesevolved.data.LifelongFlags.set(p, ENDER_TOLD);
        p.sendSystemMessage(Component.translatable("newworld.heroesevolved.ender_chest").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    /** Where somebody has room to stand and sees {@code middle}, on its own floor (never a roof over it), those nearest {@code r} blocks off first. */
    public static java.util.List<BlockPos> round(ServerLevel level, BlockPos middle, double r) {
        int far = (int) Math.ceil(r) + 2;
        java.util.List<BlockPos> out = new java.util.ArrayList<>();
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-far, -1, -far), middle.offset(far, 1, far)))
            if (at.distSqr(middle) >= 4 && sees(level, at, middle)) out.add(at.immutable());
        out.sort(java.util.Comparator.comparingDouble(at -> Math.abs(Math.sqrt(at.distSqr(middle)) - r)));
        return out;
    }
    private static boolean sees(ServerLevel level, BlockPos at, BlockPos middle) {
        BlockPos under = at.below();
        if (!level.getBlockState(under).isFaceSturdy(level, under, net.minecraft.core.Direction.UP) || !level.getFluidState(at).isEmpty()
                || !level.getBlockState(at).getCollisionShape(level, at).isEmpty() || !level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()) return false;
        var hit = level.clip(new net.minecraft.world.level.ClipContext(Vec3.atBottomCenterOf(at).add(0, 1.6, 0), Vec3.atCenterOf(middle), net.minecraft.world.level.ClipContext.Block.VISUAL,
                net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS || hit.getBlockPos().equals(middle);
    }
}

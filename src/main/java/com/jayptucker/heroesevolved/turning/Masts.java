package com.jayptucker.heroesevolved.turning;

import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.Meridian;
import com.jayptucker.heroesevolved.outpost.MeridianGuard;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.reborn.Beat;
import com.jayptucker.heroesevolved.reborn.Reborn;
import com.jayptucker.heroesevolved.reborn.SecondPage;
import com.jayptucker.heroesevolved.reborn.ThirdMast;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.structure.Finder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The relay stations' masts, turned round to push at the sky rather than listen to it (Guynorman's plan, {@link Neighbour}).
 * <b>First its Forge Energy</b> (the user, December 23, 2026): whatever any mod plugs into the {@link MastSocket} at its foot, an
 * electrokinetic's lightning, or the crank worked into it, crouching there, so a world with no tech mod can do it too. <b>Then
 * the players' powers:</b> any power used at its foot charges its coil by what the use cost, and nothing else does. The Bureau
 * hears a mast stop listening, and sends people. Full, it throws a green light at the sky that is there for good
 * ({@code client/effects/setpiece/NoonArt}). {@link #NEEDED} are enough.
 */
public final class Masts {
    public static final int NEEDED = 3;
    /** How near its foot a power charges it, and the stamina that fills it. */
    public static final double REACH = 6;
    static final float FULL = 400;
    /** The Forge Energy a second at the crank is worth: over thirteen minutes for one person, a little over three for four. */
    static final int CRANK = 500;
    /** The guards come when it has been started, and again past half: this many for one player, one more for every other one, from this far off. */
    static final int GUARDS = 2, OUT = 30;
    /** How many regions out a search for one looks. */
    private static final int RINGS = 5;
    /** Whoever is this near its foot is there for it. */
    private static final double ROUND = 40;

    private static final List<MeridianGuard> SENT = new ArrayList<>();

    private Masts() {}

    /** The foot of the mast at {@code site}: the bottom of its riser, which is its socket ({@code tools/generate-outposts.py}, {@code relay}). */
    public static BlockPos foot(OutpostStructure.Site site) { return site.cell(14, 1, 11); }

    /** The socket at {@code foot}, put in if the station was built before there was one. Null where nothing is loaded. */
    public static MastSocket.@Nullable Entity socket(ServerLevel level, BlockPos foot) {
        if (!level.hasChunkAt(foot)) return null;
        if (!level.getBlockState(foot).is(ModBlocks.MAST_SOCKET.get())) level.setBlock(foot, ModBlocks.MAST_SOCKET.get().defaultBlockState(), Block.UPDATE_ALL);
        return level.getBlockEntity(foot) instanceof MastSocket.Entity socket ? socket : null;
    }

    /** The nearest relay station whose mast nobody has turned, or null. */
    public static OutpostStructure.@Nullable Site nearest(ServerLevel level, BlockPos near) {
        var turned = TurningData.get(level.getServer()).masts;
        var start = Finder.nearest(level, OutpostStructure.RELAY, near, RINGS, s -> {
            var site = OutpostStructure.site(s);
            return site != null && !turned.contains(foot(site));
        });
        return start == null ? null : OutpostStructure.site(start);
    }

    /** Whether there is anything to charge: Guynorman has worked it out, and it isn't done. */
    private static boolean wanted(MinecraftServer server, TurningData data) { return data.plan && data.masts.size() < NEEDED && !FlareWatch.turned(server); }

    /** The socket of the mast {@code p} is at the station of, still listening, or null. */
    private static MastSocket.@Nullable Entity at(ServerPlayer p, TurningData data) {
        if (!p.level().dimension().equals(NewWorld.WORLD)) return null;
        var site = OutpostStructure.at(p.serverLevel(), p.blockPosition(), OutpostStructure.RELAY);
        return site == null || data.masts.contains(foot(site)) ? null : socket(p.serverLevel(), foot(site));
    }
    private static boolean near(ServerPlayer p, MastSocket.@Nullable Entity socket) { return socket != null && p.blockPosition().closerThan(socket.getBlockPos(), REACH); }

    /** {@code p} used a power that cost {@code cost}: at the foot of a mast that has its Forge Energy, it goes into the coil. */
    static void used(ServerPlayer p, int cost) {
        TurningData data = TurningData.get(p.server);
        if (cost <= 0 || !wanted(p.server, data)) return;
        MastSocket.Entity socket = at(p, data);
        if (near(p, socket)) used(p, socket, cost);
    }
    static void used(ServerPlayer p, MastSocket.Entity socket, int cost) {
        if (socket.powered()) charge(p.serverLevel(), socket.getBlockPos(), cost, List.of(p));
        else p.displayClientMessage(socket.status(), true);
    }

    /** {@code p} crouches at the foot of a mast: a second at the crank, which only makes electricity. */
    static void crank(ServerPlayer p, MastSocket.Entity socket) {
        if (!socket.powered()) {
            socket.energy().receiveEnergy(CRANK, false);
            p.level().playSound(null, socket.getBlockPos(), SoundEvents.CRAFTER_CRAFT, SoundSource.BLOCKS, .8F, .6F);
        }
        p.displayClientMessage(socket.powered() ? socket.status()
                : Component.translatable("story.heroesevolved.turning.crank", MastSocket.fe(socket.energy().getEnergyStored()), MastSocket.fe(socket.energy().getMaxEnergyStored())), true);
    }

    /** The mast at {@code foot} has all the Forge Energy it wants ({@link MastSocket}): everyone there hears it, and is told what it wants next. */
    static void awake(ServerLevel level, BlockPos foot) {
        level.playSound(null, foot, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 2.5F, .6F);
        level.playSound(null, foot, SoundEvents.CONDUIT_AMBIENT, SoundSource.BLOCKS, 2, .8F);
        if (!wanted(level.getServer(), TurningData.get(level.getServer()))) return;
        for (ServerPlayer p : level.getPlayers(p -> p.blockPosition().closerThan(foot, ROUND))) p.sendSystemMessage(Component.translatable("story.heroesevolved.turning.awake").withStyle(ChatFormatting.YELLOW));
    }

    static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 9) return;
        ServerLevel world = NewWorld.world(server);
        if (world == null) return;
        SENT.removeIf(g -> !g.isAlive() || g.isRemoved());
        TurningData data = TurningData.get(server);
        if (!SENT.isEmpty()) hunt(world);
        boolean wanted = wanted(server, data);
        for (ServerPlayer p : world.players()) {
            if (p.isSpectator()) continue;
            MastSocket.Entity socket = at(p, data);      // (which puts one in where there is none, before it is wanted)
            if (wanted && p.isCrouching() && near(p, socket)) crank(p, socket);
        }
    }

    /** {@code worth} goes into the coil at {@code foot}: told to {@code by}, heard at Noonday, and turned once it is full. */
    static void charge(ServerLevel level, BlockPos foot, float worth, List<ServerPlayer> by) {
        TurningData data = TurningData.get(level.getServer());
        float before = data.charge.getOrDefault(foot, 0F), share = Math.min(1, before + worth / FULL);
        data.charge.put(foot, share);
        data.setDirty();
        for (ServerPlayer p : by) p.displayClientMessage(Component.translatable("story.heroesevolved.turning.charge", Mth.floor(share * 100)), true);
        level.playSound(null, foot, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, .7F, .6F + share);
        if (before <= 0 || before < .5F && share >= .5F) send(level, foot, by, before > 0);
        if (share >= 1) turn(level, foot);
    }

    private static void turn(ServerLevel level, BlockPos foot) {
        MinecraftServer server = level.getServer();
        TurningData data = TurningData.get(server);
        data.charge.remove(foot);
        data.masts.add(foot);
        data.setDirty();
        if (level.hasChunkAt(foot) && level.getBlockEntity(foot) instanceof MastSocket.Entity socket) socket.spend();
        level.playSound(null, foot, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 4, .8F);
        level.playSound(null, foot, SoundEvents.CONDUIT_ACTIVATE, SoundSource.BLOCKS, 3, .6F);
        // (In the story somebody has come for the third of them, before anybody has got a word out.)
        if (ThirdMast.turned(server)) { Turning.sync(server); return; }
        boolean second = Reborn.running(server) && Reborn.from(server, Beat.SMOKE);
        List<ServerPlayer> told = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (FlareWatch.knows(server, p.getUUID())) told.add(p);
        for (ServerPlayer p : told) p.sendSystemMessage(Component.translatable(data.masts.size() >= NEEDED ? "story.heroesevolved.turning.masts" : "story.heroesevolved.turning.mast", data.masts.size(), NEEDED).withStyle(ChatFormatting.YELLOW));
        if (second) SecondPage.turned(told, data.masts.size());
        else Neighbour.radio(told, switch (data.masts.size()) {
            case 1 -> "I can see it! I can see it from the dome! It's gone up like a green string! Two more!";
            case 2 -> "There's another! That's two! The baker's out in the street in his slippers looking at it!";
            default -> "That's all of them! Come and see me, or go straight to Noonday if you know the way. By day. All of you, mind. Eat something first.";
        });
        Turning.sync(server);
    }

    // ------------------------------------------------------------------
    // Whoever the Bureau sends
    // ------------------------------------------------------------------

    private static void send(ServerLevel level, BlockPos foot, List<ServerPlayer> by, boolean more) {
        List<ServerPlayer> near = new ArrayList<>(level.getPlayers(p -> !p.isSpectator() && p.blockPosition().closerThan(foot, ROUND)));
        for (ServerPlayer p : by) if (!near.contains(p)) near.add(p);
        int n = GUARDS + (more ? 1 : 0) + (near.size() - 1) / 2;
        double from = level.random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < Math.min(6, n); i++) {
            double a = from + i * .22;
            int x = foot.getX() + Mth.floor(Math.cos(a) * OUT), z = foot.getZ() + Mth.floor(Math.sin(a) * OUT);
            if (!level.hasChunkAt(new BlockPos(x, 0, z))) continue;
            BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
            MeridianGuard g = ModEntities.MERIDIAN_GUARD.get().create(level);
            if (g == null || !level.getFluidState(at.below()).isEmpty()) continue;
            Vec3 stand = Vec3.atBottomCenterOf(at);
            g.moveTo(stand.x, stand.y, stand.z, level.random.nextFloat() * 360, 0);
            g.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
            g.sent(foot);
            level.addFreshEntity(g);
            SENT.add(g);
        }
        for (ServerPlayer p : near) p.sendSystemMessage(Component.translatable(more ? "story.heroesevolved.turning.guards_more" : "story.heroesevolved.turning.guards").withStyle(ChatFormatting.GRAY));
        hunt(level);
    }

    /** They make for the mast, and are after whoever is at it. */
    private static void hunt(ServerLevel level) {
        for (MeridianGuard g : SENT) {
            BlockPos foot = g.post();
            if (foot == null) continue;
            Meridian.rouse(level, List.of(g), level.getPlayers(p -> p.blockPosition().closerThan(foot, ROUND)));
        }
    }
    /** Whether {@code p} is turning one: at a station whose mast is still to be turned, or by one the guards have come for. */
    static boolean in(ServerPlayer p) {
        if (SENT.stream().anyMatch(g -> g.isAlive() && g.level() == p.level() && g.post() != null && p.blockPosition().closerThan(g.post(), ROUND))) return true;
        TurningData data = TurningData.get(p.server);
        if (!Turning.here(p.level()) || !wanted(p.server, data)) return false;
        var site = OutpostStructure.at(p.serverLevel(), p.blockPosition(), OutpostStructure.RELAY);
        return site != null && !data.masts.contains(foot(site));
    }

    /** They have seen what is coming over the fence: whoever was sent is gone. */
    public static void gone() { SENT.forEach(net.minecraft.world.entity.Entity::discard); SENT.clear(); }
    static void stop() { SENT.clear(); }
    /** The guards on their way, for tests. */
    static List<MeridianGuard> sent() { return List.copyOf(SENT); }
}

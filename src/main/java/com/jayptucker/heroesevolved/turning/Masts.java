package com.jayptucker.heroesevolved.turning;

import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.Meridian;
import com.jayptucker.heroesevolved.outpost.MeridianGuard;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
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
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The relay stations' masts, turned round to push at the sky rather than listen to it (Guynorman's plan, {@link Neighbour}):
 * any power used at a mast's foot charges its coil by what the use cost, or anyone cranks it by hand, crouching there; and
 * the Bureau hears a mast stop listening, and sends people. Full, it throws a green light at the sky that is there for good
 * ({@code client/effects/setpiece/NoonArt}). {@link #NEEDED} are enough.
 */
public final class Masts {
    public static final int NEEDED = 3;
    /** How near its foot a power charges it, the stamina that fills it, and what a second at the crank is worth. */
    static final double REACH = 6;
    static final float FULL = 400, CRANK = 4;
    /** The guards come when it has been started, and again past half: this many for one player, one more for every other one, from this far off. */
    static final int GUARDS = 2, OUT = 30;
    /** How many regions out a search for one looks. */
    private static final int RINGS = 5;

    private static final List<MeridianGuard> SENT = new ArrayList<>();

    private Masts() {}

    /** The foot of the mast at {@code site}, where people stand ({@code tools/generate-outposts.py}, {@code relay}). */
    public static BlockPos foot(OutpostStructure.Site site) { return site.cell(14, 1, 11); }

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

    /** The mast {@code p} stands at the foot of, still listening, or null. */
    private static @Nullable BlockPos at(ServerPlayer p, TurningData data) {
        if (!p.level().dimension().equals(NewWorld.WORLD)) return null;
        var site = OutpostStructure.at(p.serverLevel(), p.blockPosition(), OutpostStructure.RELAY);
        if (site == null) return null;
        BlockPos foot = foot(site);
        return data.masts.contains(foot) || !p.blockPosition().closerThan(foot, REACH) ? null : foot;
    }

    /** {@code p} used a power that cost {@code cost}: at a mast's foot it goes into the coil. */
    static void used(ServerPlayer p, int cost) {
        TurningData data = TurningData.get(p.server);
        if (cost <= 0 || !wanted(p.server, data)) return;
        BlockPos foot = at(p, data);
        if (foot != null) charge(p.serverLevel(), foot, cost, List.of(p));
    }

    static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 9) return;
        ServerLevel world = NewWorld.world(server);
        if (world == null) return;
        SENT.removeIf(g -> !g.isAlive() || g.isRemoved());
        TurningData data = TurningData.get(server);
        if (!SENT.isEmpty()) hunt(world);
        if (!wanted(server, data)) return;
        for (ServerPlayer p : world.players()) {
            if (!p.isCrouching() || p.isSpectator()) continue;
            BlockPos foot = at(p, data);
            if (foot == null) continue;
            charge(world, foot, CRANK, List.of(p));
            world.playSound(null, foot, SoundEvents.CRAFTER_CRAFT, SoundSource.BLOCKS, .8F, .6F);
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
        level.playSound(null, foot, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 4, .8F);
        level.playSound(null, foot, SoundEvents.CONDUIT_ACTIVATE, SoundSource.BLOCKS, 3, .6F);
        List<ServerPlayer> told = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (FlareWatch.knows(server, p.getUUID())) told.add(p);
        for (ServerPlayer p : told) p.sendSystemMessage(Component.translatable(data.masts.size() >= NEEDED ? "story.heroesevolved.turning.masts" : "story.heroesevolved.turning.mast", data.masts.size(), NEEDED).withStyle(ChatFormatting.YELLOW));
        Neighbour.radio(told, switch (data.masts.size()) {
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
        List<ServerPlayer> near = new ArrayList<>(level.getPlayers(p -> !p.isSpectator() && p.blockPosition().closerThan(foot, 40)));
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
            Meridian.rouse(level, List.of(g), level.getPlayers(p -> p.blockPosition().closerThan(foot, 40)));
        }
    }
    static void stop() { SENT.clear(); }
    /** The guards on their way, for tests. */
    static List<MeridianGuard> sent() { return List.copyOf(SENT); }
}

package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;
import java.util.function.Consumer;

/** What the preview needs of Vibe's own package: bands already on, beats already found, and a hand that never misses one. */
public final class VibePreviewLink {
    private VibePreviewLink() {}

    public static void reset(ServerPlayer p) {
        VibeMoves.forget(p); VibeService.forget(p); VibeBreaches.clear(); Beats.clear();
        Bands.BANDS.clear();
        Bands.BANDS.pool(p); Bands.BANDS.sync(p, true);
    }
    public static void bands(ServerPlayer p, int on, boolean ready) {
        Bands.BANDS.pool(p).amount = Math.min(on, Bands.BANDS.capacity(p));
        // Worn for as long as the scene lasts: a band slips off by itself when nothing is struck in time.
        Bands.BANDS.matched(p);
        Bands.BANDS.pool(p).amount = Math.min(on, Bands.BANDS.capacity(p));
        Bands.BANDS.pool(p).glow = ready ? 1 : 0;
        Bands.BANDS.sync(p, true);
    }
    public static void find(ServerPlayer p, List<Entity> bodies) { for (Entity e : bodies) if (e instanceof LivingEntity t) Beats.feel(p, t); }
    public static void open(ServerPlayer p, Entity body) { Beats.force(p, (LivingEntity) body); }
    /** Runs {@code blow} on the one tick in each beat that is in time. Ask every tick. */
    public static void onBeat(ServerPlayer p, Entity body, Consumer<ServerPlayer> blow) {
        double off = Beats.off((LivingEntity) body);
        if (off >= -.5 && off < .5) blow.accept(p);
    }
    public static boolean press(ServerPlayer p, VibeMoves.Move move, Press how) { Press.down(p, move.key); return VibeMoves.press(p, move, how); }
    public static void release(ServerPlayer p, VibeMoves.Move move) {
        Press.up(p, move.key);
        if (move == VibeMoves.Move.BLAST) VibeService.endStream(p);
        if (move == VibeMoves.Move.BREACH) VibeBreaches.letGo(p);
    }
    /** A floor in the Nether tuned into the first frequency and picked, so the next breach opens there. */
    public static void tuneNether(ServerPlayer p) {
        var nether = p.server.getLevel(net.minecraft.world.level.Level.NETHER);
        var at = new net.minecraft.core.BlockPos(p.getBlockX() / 8, 70, p.getBlockZ() / 8);
        nether.setChunkForced(at.getX() >> 4, at.getZ() >> 4, true);
        for (var b : net.minecraft.core.BlockPos.betweenClosed(at.offset(-7, -1, -7), at.offset(7, 6, 14)))
            nether.setBlock(b, (b.getY() < 70 ? net.minecraft.world.level.block.Blocks.CRIMSON_NYLIUM : net.minecraft.world.level.block.Blocks.AIR).defaultBlockState(), 2);
        var all = VibeFrequencies.all(p);
        all[0] = new VibeFrequencies.Frequency("", "", nether.dimension().location(), at.getBottomCenter(), 0);
        VibeFrequencies.save(p, all);
        VibeFrequencies.remember(p, 0);
    }
    public static void stride(ServerPlayer p) { Doors.stride(p, true); }
}

package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.data.EclipseCalendar;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What an Eclipse Calendar knows: the next Eclipse's day (from the server's own calendar, which also knows whether
 * today's has run already), whether one is under way, and the cycle's length. It checks twice a second and tells
 * clients and comparators only when that changes, so the renderer never guesses.
 */
public final class EclipseCalendarBlockEntity extends BlockEntity {
    private static final int CHECK_EVERY = 10;
    private long nextDay = -1;
    private boolean active, ring;
    private int interval = EclipseCalendar.DEFAULT_INTERVAL_DAYS;
    private int lastSignal = -1;

    public EclipseCalendarBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.ECLIPSE_CALENDAR_ENTITY.get(), pos, state);
    }

    /** The next Eclipse's day (0-based, as the day clock counts), or -1 before the server has said. */
    public long nextDay() { return nextDay; }
    public boolean active() { return active; }
    /** Whether that Eclipse, or the one under way, is a ring of fire. */
    public boolean ring() { return ring; }
    public int interval() { return Math.max(1, interval); }

    /** For a comparator: 15 while an Eclipse is under way, 14 on its day, one less for each day before it. */
    public int signal() {
        if (active) return 15;
        if (nextDay < 0 || level == null) return 0;
        long days = nextDay - EclipseCalendar.day(level.getDayTime());
        return (int) Math.clamp(14 - days, 0, 14);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, EclipseCalendarBlockEntity calendar) {
        if (!(level instanceof ServerLevel server) || server.getGameTime() % CHECK_EVERY != Math.floorMod(pos.asLong(), CHECK_EVERY)) return;
        calendar.refresh(server);
    }

    /** Asks the server's calendar again, and tells clients and comparators if anything moved. */
    public void refresh(ServerLevel server) {
        long today = EclipseCalendar.day(server.getServer().overworld().getDayTime());
        var sky = com.jayptucker.heroesevolved.data.EclipseSky.of(server);
        long days = EclipseService.daysToNext(server.getServer(), sky);
        boolean nowActive = days < 0, fire = nowActive ? EclipseService.isRing(server.getServer(), sky) : EclipseService.nextIsRing(server.getServer(), sky);
        long next = nowActive ? today : today + days;
        int cycle = EclipseCalendar.intervalDays();
        if (next != nextDay || nowActive != active || fire != ring || cycle != interval) {
            nextDay = next;
            active = nowActive;
            ring = fire;
            interval = cycle;
            setChanged();
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
        // The signal also steps up as the days pass with nothing else changing.
        int signal = signal();
        if (signal != lastSignal) {
            lastSignal = signal;
            server.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("next", nextDay);
        tag.putBoolean("active", active);
        tag.putBoolean("ring", ring);
        tag.putInt("interval", interval);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        nextDay = tag.contains("next") ? tag.getLong("next") : -1;
        active = tag.getBoolean("active");
        ring = tag.getBoolean("ring");
        interval = tag.contains("interval") ? tag.getInt("interval") : EclipseCalendar.DEFAULT_INTERVAL_DAYS;
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }

    @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}

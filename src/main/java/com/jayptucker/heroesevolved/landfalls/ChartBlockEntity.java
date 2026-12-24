package com.jayptucker.heroesevolved.landfalls;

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
 * The middle of the Navigator's wall: the {@link Chart} as it stands, sent to whoever can see it. Once a second, with somebody near, it is
 * worked out again, and sent only if anything on it has changed. It is never saved: the landings are ({@code newworld/NewWorldData}).
 */
public final class ChartBlockEntity extends BlockEntity {
    private static final double NEAR = 48;
    private Chart chart = Chart.BLANK;

    public ChartBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.LANDING_CHART_ENTITY.get(), pos, state); }

    public Chart chart() { return chart; }

    static void serverTick(Level level, BlockPos pos, BlockState state, ChartBlockEntity board) {
        if (!(level instanceof ServerLevel server) || !server.hasNearbyAlivePlayer(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, NEAR)) return;
        Landfalls.survey(server.getServer());
        if (server.getGameTime() % 20 != Math.floorMod(pos.asLong(), 20)) return;
        board.refresh(server);
        Landfalls.attend(server, pos);
    }
    /** Works it out again, and tells everyone who can see it if anything has changed. */
    public void refresh(ServerLevel server) {
        Chart now = Landfalls.chart(server.getServer());
        // (Somebody fell off the edge of the old sheet: it stays up until the country round the new one is known.)
        if (now.equals(chart) || now.land().length == 0 && chart.land().length > 0) return;
        chart = now;
        server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("chart")) chart = Chart.load(tag.getCompound("chart"));
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.put("chart", chart.save());
        return tag;
    }
    @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}

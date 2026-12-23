package com.jayptucker.heroesevolved.helix;

import com.jayptucker.heroesevolved.meteor.Meteor;
import com.jayptucker.heroesevolved.meteor.Meteors;
import com.jayptucker.heroesevolved.meteor.Starfall;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The Meteor Radar (Trello #250, December 2026). While stars are falling (or any meteor is in the sky) it sweeps, burning
 * {@link MachinePower#RADAR}'s RF a tick and a Corona every ten minutes of sweeping, and its dish turns. It hears every
 * meteor coming down within {@link #RANGE} blocks the moment it sets out, sounds its siren, gives a redstone signal
 * while one is inbound, and tells everyone within {@link #TELL} blocks where and when it lands. It also hears tonight's
 * great meteor a minute before it appears ({@link Starfall#greatIn}), before anyone knows where it will fall.
 */
public final class MeteorRadar {
    private MeteorRadar() {}

    public static final int RANGE = 160, TELL = 96, EARLY = 1200;

    public static final class Block extends CellMachine.Block {
        public static final MapCodec<Block> CODEC = simpleCodec(Block::new);

        public Block(Properties properties) { super(properties, HelixMachines.RADAR_ENTITY, Entity::new); }

        @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

        @Override protected boolean isSignalSource(BlockState state) { return true; }

        @Override protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
            return level.getBlockEntity(pos) instanceof Entity radar && radar.inbound ? 15 : 0;
        }
    }

    /**
     * The radar's insides. What it has already done this night is saved with it (how long it has swept, the meteors it
     * has called out, the great meteor it warned of), so a chunk that unloads and loads again neither pays a fresh Corona
     * nor sounds its alarms twice.
     */
    public static final class Entity extends CellMachine.Entity {
        private final Set<Integer> heard = new HashSet<>();
        private boolean inbound;
        /** When the great meteor it last warned of was due (overworld game time), or -1. */
        private long warnedFor = -1;
        private int sweptTicks;

        public Entity(BlockPos pos, BlockState state) { super(HelixMachines.RADAR_ENTITY.get(), pos, state, MachinePower.RADAR); }

        public boolean inbound() { return inbound; }

        /** Whether it has already called {@code m} out. */
        public boolean heard(Meteor m) { return heard.contains(m.id()); }

        @Override protected String statusKey() { return "block.heroesevolved.meteor_radar.status"; }

        @Override protected Component doing() {
            return Component.translatable(getBlockState().getValue(CellMachine.ACTIVE) ? "block.heroesevolved.meteor_radar.sweeping"
                    : "block.heroesevolved.meteor_radar.idle");
        }

        @Override
        protected boolean work(ServerLevel level, BlockPos pos) {
            // Its own world's sky only: one in the new world hears nothing of the old one's stars.
            boolean sky = Starfall.active(level) || Meteors.all().stream().anyMatch(m -> m.level() == level);
            if (!sky) {
                heard.clear();
                warnedFor = -1;
                setInbound(level, pos, false);
                return false;
            }
            // Sweeping: RF every tick, a Corona as each ten minutes of sweeping starts.
            boolean corona = sweptTicks % spec.coronaTicks() == 0;
            if (!pay(corona ? spec.corona() : 0, spec.perTick())) { setInbound(level, pos, false); return false; }
            sweptTicks++;
            if (level.getGameTime() % 10 != 0) return true;
            Vec3 here = Vec3.atCenterOf(pos);
            boolean any = false;
            for (Meteor m : Meteors.all()) {
                if (m.level() != level || m.land().subtract(here).horizontalDistanceSqr() > (double) RANGE * RANGE) continue;
                any = true;
                if (heard.add(m.id())) report(level, pos, m);
            }
            heard.removeIf(id -> Meteors.get(id) == null);
            long great = Starfall.active(level) ? Starfall.greatIn(level.getServer()) : -1;
            // One warning a great meteor: the same one is due at the same time (give or take the Starfall's second), and
            // the next night's is far later.
            long due = level.getServer().overworld().getGameTime() + great;
            if (great >= 0 && great <= EARLY && (warnedFor < 0 || Math.abs(due - warnedFor) > EARLY)) {
                warnedFor = due;
                siren(level, pos, 0.5F);
                tell(level, pos, Component.translatable("block.heroesevolved.meteor_radar.great_soon", Math.max(1, great / 20))
                        .withStyle(ChatFormatting.GOLD));
            }
            setInbound(level, pos, any);
            return true;
        }

        private void setInbound(ServerLevel level, BlockPos pos, boolean now) {
            if (inbound == now) return;
            inbound = now;
            level.updateNeighborsAt(pos, getBlockState().getBlock());
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            tag.putInt("Swept", sweptTicks);
            if (warnedFor >= 0) tag.putLong("WarnedFor", warnedFor);
            if (inbound) tag.putBoolean("Inbound", true);
            // Each meteor it has called out, with where that one lands: meteors are numbered afresh after a restart.
            List<Integer> ids = new ArrayList<>();
            List<Long> lands = new ArrayList<>();
            for (int id : heard) {
                Meteor m = Meteors.get(id);
                if (m == null) continue;
                ids.add(id);
                lands.add(BlockPos.containing(m.land()).asLong());
            }
            if (!ids.isEmpty()) {
                tag.putIntArray("Heard", ids);
                tag.putLongArray("HeardAt", lands);
            }
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            sweptTicks = tag.getInt("Swept");
            warnedFor = tag.contains("WarnedFor") ? tag.getLong("WarnedFor") : -1;
            inbound = tag.getBoolean("Inbound");
            heard.clear();
            // Only meteors still in the sky, and the same ones (same number, same landing), are already called out.
            int[] ids = tag.getIntArray("Heard");
            long[] lands = tag.getLongArray("HeardAt");
            for (int i = 0; i < Math.min(ids.length, lands.length); i++) {
                Meteor m = Meteors.get(ids[i]);
                if (m != null && BlockPos.containing(m.land()).asLong() == lands[i]) heard.add(ids[i]);
            }
        }

        private void report(ServerLevel level, BlockPos pos, Meteor m) {
            Vec3 here = Vec3.atCenterOf(pos);
            Vec3 d = m.land().subtract(here);
            int distance = (int) Math.round(Math.sqrt(d.horizontalDistanceSqr()));
            String way = distance < 4 ? "right here" : compass(Math.toDegrees(Math.atan2(d.x, -d.z)));
            int seconds = Math.max(1, m.left() / 20);
            siren(level, pos, m.great() ? 0.5F : 0.9F);
            tell(level, pos, Component.translatable(m.great() ? "block.heroesevolved.meteor_radar.great" : "block.heroesevolved.meteor_radar.star",
                    distance, way, seconds).withStyle(m.great() ? ChatFormatting.RED : ChatFormatting.AQUA));
        }

        private static void siren(ServerLevel level, BlockPos pos, float pitch) {
            level.playSound(null, pos, SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), SoundSource.BLOCKS, 3F, pitch);
            level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 2F, pitch * 1.5F);
        }

        private static void tell(ServerLevel level, BlockPos pos, Component line) {
            for (ServerPlayer p : level.players())
                if (p.blockPosition().distSqr(pos) <= (double) TELL * TELL) p.sendSystemMessage(line);
        }
    }

    static String compass(double degrees) {
        String[] points = {"north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west"};
        return points[Math.floorMod((int) Math.round(degrees / 45), 8)];
    }
}

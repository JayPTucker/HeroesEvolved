package com.jayptucker.heroesevolved.helix;

import com.jayptucker.heroesevolved.meteor.Meteor;
import com.jayptucker.heroesevolved.meteor.Meteors;
import com.jayptucker.heroesevolved.meteor.Starfall;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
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

    public static final class Entity extends CellMachine.Entity {
        private final Set<Integer> heard = new HashSet<>();
        private boolean warnedGreat, inbound;
        private int sweptTicks;

        public Entity(BlockPos pos, BlockState state) { super(HelixMachines.RADAR_ENTITY.get(), pos, state, MachinePower.RADAR); }

        public boolean inbound() { return inbound; }

        @Override protected String statusKey() { return "block.heroesevolved.meteor_radar.status"; }

        @Override protected Component doing() {
            return Component.translatable(getBlockState().getValue(CellMachine.ACTIVE) ? "block.heroesevolved.meteor_radar.sweeping"
                    : "block.heroesevolved.meteor_radar.idle");
        }

        @Override
        protected boolean work(ServerLevel level, BlockPos pos) {
            boolean sky = Starfall.active(level.getServer()) || !Meteors.all().isEmpty();
            if (!sky) {
                heard.clear();
                warnedGreat = false;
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
                if (m.land().subtract(here).horizontalDistanceSqr() > (double) RANGE * RANGE) continue;
                any = true;
                if (heard.add(m.id())) report(level, pos, m);
            }
            heard.removeIf(id -> Meteors.get(id) == null);
            long great = Starfall.greatIn(level.getServer());
            if (great >= 0 && great <= EARLY && !warnedGreat) {
                warnedGreat = true;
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

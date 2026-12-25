package com.jayptucker.heroesevolved.helix;

import com.jayptucker.heroesevolved.builds.BuildFalls;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.gifted.GiftedMob;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.meteor.Meteor;
import com.jayptucker.heroesevolved.meteor.Meteors;
import com.jayptucker.heroesevolved.meteor.Starfall;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.nights.FallenLight;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.registry.ModMenus;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.LongStream;

/**
 * The Fallfinder (id {@code meteor_radar}; Trello #250, December 2026): it listens for whatever has come down out of the sky within
 * {@link #RANGE} blocks, twice as far for each Range Upgrade ({@link #range}), burning {@link MachinePower#RADAR}'s RF a tick and
 * a Corona every ten minutes of sweeping, and its dish turns.
 * <ul>
 *   <li><b>In the old world</b> it sweeps while stars are falling (or any meteor is in the sky): it hears every meteor coming down in range the moment
 *   it sets out, sounds its siren, gives a redstone signal while one is inbound, and tells everyone within {@link #TELL}
 *   blocks where and when it lands. It also hears tonight's great meteor a minute before it appears ({@link Starfall#greatIn}),
 *   before anyone knows where it will fall.</li>
 *   <li><b>In the new world</b> no stars fall, but plenty else has. It always sweeps, and calls out pieces of fallen light, lying or walking
 *   ({@link FallenLight}), old builds on their way down ({@link BuildFalls#coming}) and the freighter, until somebody has her
 *   compass; and gives a redstone signal, stronger the nearer it is, while there is anything in range.</li>
 * </ul>
 */
public final class MeteorRadar {
    private MeteorRadar() {}

    public static final int RANGE = 160, TELL = 96, EARLY = 1200;

    /** How often it listens in the new world, in ticks. */
    private static final int LISTENS = 100;

    /** How far off it hears with {@code upgrades} Range Upgrades. */
    public static int range(int upgrades) { return RANGE << upgrades; }

    public static final class Block extends CellMachine.Block {
        public static final MapCodec<Block> CODEC = simpleCodec(Block::new);

        public Block(Properties properties) { super(properties, HelixMachines.RADAR_ENTITY, Entity::new); }

        @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

        @Override protected boolean isSignalSource(BlockState state) { return true; }

        @Override protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
            return level.getBlockEntity(pos) instanceof Entity radar ? radar.signal() : 0;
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
        /** In the new world: what it has already called out, and the nearest thing it hears now, with how far off that is. */
        private final Set<UUID> called = new HashSet<>();
        private @Nullable Component nearest;
        private int off;

        public Entity(BlockPos pos, BlockState state) { super(HelixMachines.RADAR_ENTITY.get(), pos, state, MachinePower.RADAR); }

        public boolean inbound() { return inbound; }

        @Override public int reach() { return range(upgrades()); }

        /** Its redstone signal: full while a meteor is inbound; in the new world, 1 at the edge of its range to 15 close by. */
        int signal() { return !inbound ? 0 : nearest == null ? 15 : Math.clamp(15 - 14L * off / reach(), 1, 15); }

        /** Whether it has already called {@code m} out. */
        public boolean heard(Meteor m) { return heard.contains(m.id()); }

        @Override protected Supplier<MenuType<GuardMenu>> menu() { return ModMenus.FALLFINDER; }
        @Override protected String stopped() { return waiting(spec.perTick()); }

        /** What it hears, nearest first, as its screen's scope shows it ({@link #blip}). */
        private List<Found> hears = List.of();
        private long heardAt;
        /** How many of them its screen has room for, and how many numbers each is: what, which way (degrees clockwise from north), how far, and seconds till it lands. */
        public static final int BLIPS = 5, BLIP = 4;
        /** What a blip is, in the order of its screen's shapes. */
        public static final List<String> KINDS = List.of("walking", "lying", "build", "ship", "meteor");

        @Override protected int own(int index) {
            if (index == 0) return Math.min(BLIPS, hears.size());
            int at = (index - 1) / BLIP;
            return at < Math.min(BLIPS, hears.size()) ? blip(hears.get(at), (index - 1) % BLIP) : 0;
        }

        private int blip(Found f, int number) {
            Vec3 d = f.at.subtract(Vec3.atCenterOf(worldPosition));
            return switch (number) {
                case 0 -> KINDS.indexOf(f.what);
                case 1 -> Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(d.x, -d.z))), 360);
                case 2 -> (int) Math.round(d.horizontalDistance());
                default -> f.ticks == 0 ? 0 : (int) Math.clamp((f.ticks - level.getGameTime() + heardAt) / 20, 1, Short.MAX_VALUE);
            };
        }

        @Override protected String statusKey() { return "block.heroesevolved.meteor_radar.status"; }

        @Override protected Component doing() {
            if (!getBlockState().getValue(CellMachine.ACTIVE))
                return Component.translatable("block.heroesevolved.meteor_radar." + (NewWorld.is(level) ? "waiting" : "idle"));
            return nearest != null ? nearest : Component.translatable("block.heroesevolved.meteor_radar.sweeping", reach());
        }

        @Override
        protected boolean work(ServerLevel level, BlockPos pos) {
            if (NewWorld.is(level)) return listen(level, pos);
            // Its own world's sky only.
            boolean falling = Starfall.active(level) || Meteors.all().stream().anyMatch(m -> m.level() == level);
            if (!falling) {
                heard.clear();
                hears = List.of();
                warnedFor = -1;
                setInbound(level, pos, false);
                return false;
            }
            if (!sweep()) { hears = List.of(); setInbound(level, pos, false); return false; }
            if (level.getGameTime() % 10 != 0) return true;
            Vec3 here = Vec3.atCenterOf(pos);
            boolean any = false;
            List<Found> sky = new ArrayList<>();
            for (Meteor m : Meteors.all()) {
                if (m.level() != level || m.land().subtract(here).horizontalDistanceSqr() > (double) reach() * reach()) continue;
                any = true;
                sky.add(new Found("meteor", new UUID(1, m.id()), m.land(), Math.max(20, m.left())));
                if (heard.add(m.id())) report(level, pos, m);
            }
            heard.removeIf(id -> Meteors.get(id) == null);
            hears(level, sky, here);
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

        /** Puts what it hears nearest first, and keeps it for its screen. */
        private void hears(ServerLevel level, List<Found> all, Vec3 here) {
            all.sort(Comparator.comparingDouble(f -> f.at.subtract(here).horizontalDistanceSqr()));
            hears = List.copyOf(all);
            heardAt = level.getGameTime();
        }

        /** One tick of sweeping: RF every tick, a Corona as each ten minutes of it starts. */
        private boolean sweep() {
            boolean corona = sweptTicks % spec.coronaTicks() == 0;
            if (!pay(corona ? spec.corona() : 0, spec.perTick())) return false;
            sweptTicks++;
            return true;
        }

        /** The new world: what has come down round here. */
        private boolean listen(ServerLevel level, BlockPos pos) {
            if (!sweep()) {
                nearest = null;
                hears = List.of();
                setInbound(level, pos, false);
                return false;
            }
            if (sweptTicks % LISTENS != 1) return true;
            List<Found> all = new ArrayList<>();
            Vec3 here = Vec3.atCenterOf(pos);
            double far = (double) reach() * reach();
            for (GiftedMob g : GiftedMobs.all())
                if (g.mob().level() == level && g.mob().isAlive() && FallenLight.is(g.mob())) all.add(new Found("walking", g.mob().getUUID(), g.mob().position(), 0));
            for (ItemEntity item : level.getEntities(EntityType.ITEM, e -> e.isAlive() && e.getItem().is(ModItems.FALLEN_LIGHT.get())))
                all.add(new Found("lying", item.getUUID(), item.position(), 0));
            for (BuildFalls.Coming c : BuildFalls.coming(level)) all.add(new Found("build", new UUID(c.id(), 0), c.land(), c.ticks()));
            Dungeons.pull(level.getServer()).filter(at -> at.dimension() == level.dimension())
                    .ifPresent(at -> all.add(new Found("ship", new UUID(0, at.pos().asLong()), Vec3.atCenterOf(at.pos()), 0)));
            all.removeIf(f -> f.at.subtract(here).horizontalDistanceSqr() > far);
            hears(level, all, here);
            called.removeIf(id -> all.stream().noneMatch(f -> f.id.equals(id)));
            for (Found f : all) if (called.add(f.id)) {
                level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 2F, f.what.equals("build") ? .8F : 1.6F);
                tell(level, pos, Component.translatable("block.heroesevolved.meteor_radar.call", f.line(here)).withStyle(ChatFormatting.AQUA));
            }
            int was = signal();
            nearest = all.isEmpty() ? null : all.getFirst().line(here);
            off = all.isEmpty() ? 0 : (int) Math.sqrt(all.getFirst().at.subtract(here).horizontalDistanceSqr());
            inbound = nearest != null;
            if (signal() != was) level.updateNeighborsAt(pos, getBlockState().getBlock());
            setChanged();
            return true;
        }

        /** Something it hears: what it is, which one, where, and in how many ticks it lands (0 if it has). */
        private record Found(String what, UUID id, Vec3 at, int ticks) {
            Component line(Vec3 from) {
                return Component.translatable("block.heroesevolved.meteor_radar." + what, (int) Math.round(Math.sqrt(at.subtract(from).horizontalDistanceSqr())),
                        BuildFalls.way(from, at), Math.max(1, ticks / 20));
            }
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
            if (!called.isEmpty()) tag.put("Called", new LongArrayTag(called.stream().flatMapToLong(id -> LongStream.of(id.getMostSignificantBits(), id.getLeastSignificantBits())).toArray()));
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
            called.clear();
            long[] ids64 = tag.getLongArray("Called");
            for (int i = 0; i + 1 < ids64.length; i += 2) called.add(new UUID(ids64[i], ids64[i + 1]));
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

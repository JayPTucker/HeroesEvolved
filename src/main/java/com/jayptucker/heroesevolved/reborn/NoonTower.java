package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.network.NoonLightPayload;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.NoonIronworkBlock;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock.Condition;
import com.jayptucker.heroesevolved.structure.Blueprint;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The story's Noonday ({@link Noonday}) as the story needs it (docs/volume-two-chapter-one.md, "The ending"): who may come near,
 * the iron across the way down to its hall, the reactor room at the top of its tower with Lily's glass bolted into it, every
 * lamp out for the run, and how it stands once the reactor has gone up in there and the room has held. Asked every second and put right, so a restart, the console
 * or an older world's tower all come out the same; what plays in it is {@link DeepHall}, {@link LastRun} and {@link IronDoor}.
 * <ul>
 *   <li><b>Nobody gets within {@link TowerGeometry#KEEP} blocks of its fence without the people it takes</b>
 *   ({@link Team.Quest#NOONDAY}), until the door has shut. Whoever is inside that already stays.</li>
 *   <li>Only blocks two of its drawings differ in are touched, so nothing anyone has built elsewhere in it is put back.</li>
 *   <li>With the story switched off it is the Bureau's again: the way down open, the lamps lit, nobody in the glass.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class NoonTower {
    static final String WHOLE = "outpost/noonday", TOWER = "outpost/noonday_tower", AFTER = "outpost/noonday_tower_after";
    /** The flags of {@link RebornData}: its tower has the reactor room; the reactor has gone up in it; the lamps are out; the iron is open. */
    static final String HEADED = "noonday:head", BURNT = "noonday:after", DARK = "noonday:dark", OPEN = "noonday:open";
    private static final String LILY = HeroesEvolved.MOD_ID + "_lily_noon";
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static final Map<String, List<Blueprint.Cell>> DRAWN = new HashMap<>();
    private static @Nullable Map<BlockPos, BlockState> lamps;
    private static @Nullable StoryActorEntity lily;
    /** Where each person near it last rightly stood. */
    private static final Map<UUID, Vec3> GOOD = new HashMap<>();
    /** What each player's game was last told about its light. */
    private static final Map<UUID, NoonLightPayload> TOLD = new HashMap<>();

    private NoonTower() {}

    // ------------------------------------------------------------------
    // Its drawings, and putting blocks down
    // ------------------------------------------------------------------

    /** Every cell of a drawing, air included, from the ground up, so nothing that stands on something is put down before it. */
    private static List<Blueprint.Cell> drawn(String drawing) {
        return DRAWN.computeIfAbsent(drawing, d -> Blueprint.load(d).cells().stream().sorted(Comparator.comparingInt(c -> c.offset().getY())).toList());
    }
    static BlockState state(Blueprint.Cell cell) { return cell.state() == null ? Blocks.AIR.defaultBlockState() : cell.state(); }

    /** What puts its blocks down, by their place in the drawing: in the world, or only on one player's screen (the console's showings). */
    static final class Brush {
        final ServerLevel world;
        final Site site;
        private final @Nullable ServerPlayer only;
        private final Set<BlockPos> shown = new HashSet<>();

        Brush(ServerLevel world, Site site, @Nullable ServerPlayer only) {
            this.world = world;
            this.site = site;
            this.only = only;
        }
        BlockPos cell(BlockPos c) { return site.cell(c.getX(), c.getY(), c.getZ()); }
        void set(BlockPos c, BlockState state) {
            BlockPos at = cell(c);
            BlockState now = state.rotate(site.turn());
            if (only != null) {
                shown.add(at);
                only.connection.send(new ClientboundBlockUpdatePacket(at, now));
            } else if (!world.getBlockState(at).equals(now)) world.setBlock(at, now, QUIET);
        }
        void set(int x, int y, int z, BlockState state) { set(new BlockPos(x, y, z), state); }
        /** A showing is over: whoever it was for sees what is really there again. */
        void real() {
            if (only != null && !only.hasDisconnected()) for (BlockPos at : shown) only.connection.send(new ClientboundBlockUpdatePacket(at, world.getBlockState(at)));
            shown.clear();
        }

        // ---- the parts of it that move

        /** The reactor room's door: open, shut, or lifted out while it is drawn moving. */
        void leaf(Leaf how) {
            for (int c = 0; c < NoonIronworkBlock.WIDE; c++) for (int r = 0; r < NoonIronworkBlock.HIGH; r++) {
                BlockState iron = NoonIronworkBlock.leaf(Direction.WEST, c, r);
                set(14, 33 + r, 52 - c, how == Leaf.OPEN ? iron : Blocks.AIR.defaultBlockState());
                set(14, 33 + r, 55 - c, how == Leaf.SHUT ? iron : how == Leaf.MARKED ? NoonIronworkBlock.marked(Direction.WEST, c, r) : how == Leaf.BOWED ? iron.setValue(NoonIronworkBlock.PART, iron.getValue(NoonIronworkBlock.PART) + NoonIronworkBlock.BENT) : Blocks.AIR.defaultBlockState());
            }
        }
        /** The button on the inside of the wall: waiting, or pushed in. */
        void button(boolean pushed) { set(TowerGeometry.BUTTON, NoonIronworkBlock.part(Direction.SOUTH, pushed ? NoonIronworkBlock.PRESSED : NoonIronworkBlock.BUTTON)); }
        /** Every needle in the room: at rest, or past the red. */
        void gauges(boolean red) {
            for (int x = TowerGeometry.GAUGE_X0; x <= TowerGeometry.GAUGE_X1; x++) for (int y = TowerGeometry.GAUGE_Y0; y <= TowerGeometry.GAUGE_Y1; y++)
                set(x, y, TowerGeometry.GAUGE_Z, NoonIronworkBlock.part(Direction.NORTH, red ? NoonIronworkBlock.GAUGE_RED : NoonIronworkBlock.GAUGE));
        }
        /** Her glass, bolted against the reactor, or the bare floor there. */
        void pod(boolean there, boolean open, Condition how) {
            BlockState pod = ModBlocks.CRYOCHAMBER.get().defaultBlockState().setValue(CryoChamberBlock.FACING, Direction.WEST).setValue(CryoChamberBlock.OPEN, open).setValue(CryoChamberBlock.CONDITION, how);
            set(TowerGeometry.POD, there ? pod.setValue(CryoChamberBlock.HALF, DoubleBlockHalf.LOWER) : Blocks.AIR.defaultBlockState());
            set(TowerGeometry.POD.above(), there ? pod.setValue(CryoChamberBlock.HALF, DoubleBlockHalf.UPPER) : Blocks.AIR.defaultBlockState());
        }
        /** Everything the tower's two drawings differ in, as it is before the reactor goes, or after; and nobody's glass in there once it has. */
        void burnt(boolean now) {
            burnt(now, 0, 1000);
            if (now) pod(false, false, Condition.SOUND);
        }
        /** The same, only what is from {@code from} to {@code to} blocks from the heart of the reactor. */
        void burnt(boolean now, double from, double to) {
            Map<BlockPos, BlockState> was = new HashMap<>();
            for (Blueprint.Cell c : drawn(now ? TOWER : AFTER)) was.put(c.offset(), state(c));
            for (Blueprint.Cell c : drawn(now ? AFTER : TOWER)) {
                double off = Vec3.atCenterOf(c.offset().offset(TowerGeometry.HEAD)).distanceTo(TowerGeometry.HEART);
                if (off >= from && off < to && !state(c).equals(was.get(c.offset()))) lay(c, now ? AFTER : TOWER);
            }
        }
        /** The tower's head as it was drawn, all of it: whatever has been knocked out of it is back. */
        void whole() { for (Blueprint.Cell c : drawn(TOWER)) lay(c, TOWER); }
        private void lay(Blueprint.Cell c, String drawing) {
            BlockPos in = c.offset().offset(TowerGeometry.HEAD);
            boolean written = c.marker() != null && only == null && !world.getBlockState(cell(in)).equals(state(c).rotate(site.turn()));
            set(in, state(c));
            if (written) Blueprint.load(drawing).sign(world, cell(in), c.marker());
        }
    }
    enum Leaf { OPEN, SHUT, MARKED, BOWED, NONE }

    // ---- its lamps

    /** Every lamp in its drawing but those the sun's table and shaft are made of, by its place in it. */
    static Map<BlockPos, BlockState> lamps() {
        if (lamps == null) {
            lamps = new HashMap<>();
            // (Its cells are counted from its anchor, which is the ground: 16 up from the corner a Site counts from.)
            Blueprint whole = Blueprint.load(WHOLE);
            for (Blueprint.Cell c : drawn(WHOLE)) if (c.state() != null && !dim(c.state()).equals(c.state())) lamps.put(c.offset().offset(whole.anchorX, whole.anchorY, whole.anchorZ), c.state());
        }
        return lamps;
    }
    /** A lamp with nothing in it: the same thing where the game has it unlit, else what is nearest to it. */
    static BlockState dim(BlockState lamp) {
        if (lamp.is(Blocks.SEA_LANTERN)) return Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        if (lamp.is(Blocks.SHROOMLIGHT)) return Blocks.BROWN_CONCRETE.defaultBlockState();
        if (lamp.is(Blocks.VERDANT_FROGLIGHT)) return Blocks.GREEN_TERRACOTTA.defaultBlockState();
        // (An unlit torch of redstone looks round, finds nothing keeping it out, and lights itself again.)
        if (lamp.is(Blocks.REDSTONE_TORCH)) return Blocks.RED_CANDLE.defaultBlockState();
        if (lamp.is(Blocks.REDSTONE_WALL_TORCH)) return Blocks.AIR.defaultBlockState();
        if (lamp.getBlock() instanceof LanternBlock) return (lamp.getValue(LanternBlock.HANGING) ? Blocks.CHAIN : Blocks.AIR).defaultBlockState();
        if (lamp.hasProperty(BlockStateProperties.LIT) && lamp.getValue(BlockStateProperties.LIT) && lamp.getLightEmission() > 0) return lamp.setValue(BlockStateProperties.LIT, false);
        return lamp;
    }
    /** The same lamp burst. */
    static BlockState burst(BlockState lamp) { return lamp.is(Blocks.SEA_LANTERN) || lamp.is(Blocks.SHROOMLIGHT) || lamp.is(Blocks.VERDANT_FROGLIGHT) ? Blocks.BLACK_CONCRETE.defaultBlockState() : dim(lamp); }
    /** Whether {@code there} is what {@code lamp} is when it is out, and not something else somebody has put in its place. */
    private static boolean out(BlockState there, BlockState lamp) { return there.equals(dim(lamp)) || there.equals(burst(lamp)); }

    /** One lamp of it goes out, if it is still there and lit. */
    static boolean douse(Brush b, BlockPos at) {
        BlockState lamp = lamps().get(at);
        if (lamp == null || b.only == null && !b.world.getBlockState(b.cell(at)).equals(lamp.rotate(b.site.turn()))) return false;
        b.set(at, dim(lamp));
        return true;
    }
    /** All of them, out or lit again. */
    static void dark(Brush b, boolean now) {
        lamps().forEach((at, lamp) -> {
            if (now) douse(b, at);
            else if (b.only == null && out(b.world.getBlockState(b.cell(at)), lamp)) b.set(at, lamp);
        });
        if (b.only == null) RebornData.get(b.world.getServer()).flag(DARK, now);
    }

    // ------------------------------------------------------------------
    // How it stands
    // ------------------------------------------------------------------

    /** Every block of it, its fence the edge. */
    static AABB box(Site s) { return new AABB(TowerGeometry.at(s, Vec3.ZERO), TowerGeometry.at(s, new Vec3(TowerGeometry.WIDE, 60, TowerGeometry.DEEP))); }
    static double off(Site s, Vec3 at) { return KeepOut.off(box(s), at, 24, 90); }
    /** Everybody near enough to it to be there together. */
    static List<ServerPlayer> round(ServerLevel world, Site s) { return KeepOut.round(world, box(s), 24, 90, TowerGeometry.ROUND); }
    static boolean loaded(ServerLevel world, Site s) { return world.hasChunksAt(s.cell(0, 0, 0), s.cell(TowerGeometry.WIDE - 1, 0, TowerGeometry.DEEP - 1)); }
    /** Where {@code at} is in its drawing. */
    static Vec3 in(Site s, Vec3 at) { double[] xz = s.local(at); return new Vec3(xz[0], at.y - s.origin().getY(), xz[1]); }

    /** Whether the story keeps people away from it who can't do what is to be done in it. */
    static boolean kept(MinecraftServer server) { return Reborn.on(server) && Reborn.beat(server).before(Beat.AFTER); }
    /** Whether the iron is across the way down to its hall. */
    static boolean shut(MinecraftServer server) { return Reborn.on(server) && Reborn.beat(server).before(Beat.RUN) && !RebornData.get(server).flag(OPEN); }
    private static boolean holds(MinecraftServer server) { return Reborn.from(server, Beat.FAR) && Reborn.beat(server).before(Beat.AFTER); }

    /** Whether {@code p} is in the middle of the story's mission there: its yard, its tower or the hall under it ({@code mission/Missions}). */
    public static boolean in(ServerPlayer p) {
        if (!holds(p.server) || p.level() != NewWorld.world(p.server)) return false;
        Site site = Noonday.site(p.server);
        return site != null && off(site, p.position()) <= TowerGeometry.KEEP;
    }

    /**
     * One look at it: each part of it that isn't as the story has it is put right. Left alone while a film plays there, which
     * moves the same blocks.
     */
    static void keep(ServerLevel world, Site site) {
        MinecraftServer server = world.getServer();
        if (DeepHall.playing() || IronDoor.playing() || !loaded(world, site)) return;
        RebornData d = RebornData.get(server);
        Brush b = new Brush(world, site, null);
        if (!d.flag(HEADED)) {
            // (A world whose Noonday was built before it had one: a new one's own drawing has it already.)
            if (!(world.getBlockState(site.cell(14, 33, 52)).getBlock() instanceof NoonIronworkBlock)) b.whole();
            d.flag(HEADED, true);
        }
        // (Built while its button was still beside the door.)
        if (world.getBlockState(site.cell(14, 34, 56)).getBlock() instanceof NoonIronworkBlock) b.whole();
        boolean on = Reborn.on(server), after = Reborn.from(server, Beat.AFTER), run = on && Reborn.at(server, Beat.RUN);
        if (on && d.flag(BURNT) != after) {
            b.burnt(after);
            if (!after) { b.leaf(Leaf.OPEN); b.button(false); b.gauges(false); }
            d.flag(BURNT, after);
        }
        if (d.flag(DARK) != run) dark(b, run);
        iron(b, shut(server));
        boolean there = holds(server), stands = world.getBlockState(site.cell(TowerGeometry.POD.getX(), TowerGeometry.POD.getY(), TowerGeometry.POD.getZ())).getBlock() instanceof CryoChamberBlock;
        if (there != stands && !d.flag(BURNT)) b.pod(there, false, Condition.FROSTED);
        if (there) lily(world, site); else if (lily != null) { lily.discard(); lily = null; }
    }

    // ---- the iron across the way down

    /** It is across the foot of the stair, or slid away. */
    static void iron(Brush b, boolean shut) { iron(b, shut ? 0 : NoonIronworkBlock.WIDE); }
    /** The same {@code gone} blocks of the way into the wall. */
    static void iron(Brush b, int gone) {
        for (int c = 0; c < NoonIronworkBlock.WIDE; c++) for (int r = 0; r < NoonIronworkBlock.HIGH; r++) {
            // (Its outside looks south, so the edge that shuts is at the east; it slides west.)
            int part = c - gone;
            b.set(TowerGeometry.HALL_X + NoonIronworkBlock.WIDE - 1 - c, TowerGeometry.HALL_Y + r, TowerGeometry.HALL_Z, part < 0 ? Blocks.AIR.defaultBlockState() : NoonIronworkBlock.leaf(Direction.SOUTH, part, r));
        }
    }
    /** Whether {@code at} is a cell of it. */
    static boolean iron(Site site, BlockPos at) {
        Vec3 in = in(site, Vec3.atCenterOf(at));
        return (int) Math.floor(in.z) == TowerGeometry.HALL_Z && in.x > TowerGeometry.HALL_X && in.x < TowerGeometry.HALL_X + 3 && in.y > TowerGeometry.HALL_Y && in.y < TowerGeometry.HALL_Y + 4;
    }

    /** Lily behind the glass at the top of it, or null while that chunk is asleep. */
    static @Nullable StoryActorEntity lily(ServerLevel world, Site site) {
        if (lily != null && !lily.isRemoved()) return lily;
        Vec3 at = TowerGeometry.at(site, new Vec3(18.5, TowerGeometry.FLOOR + .06, 54.5));
        BlockPos cell = BlockPos.containing(at);
        if (!world.isPositionEntityTicking(cell) || !world.areEntitiesLoaded(ChunkPos.asLong(cell))) return null;
        lily = StoryActorEntity.spawn(world, Role.LILY, at, yaw(site, 90), LILY);
        if (lily != null) lily.pose(Pose.SEALED);
        return lily;
    }
    /** A bearing of the drawing (0 south, 90 west) in the world. */
    static float yaw(Site site, float in) {
        return switch (site.turn()) { case NONE -> in; case CLOCKWISE_90 -> in + 90; case CLOCKWISE_180 -> in + 180; case COUNTERCLOCKWISE_90 -> in - 90; };
    }

    // ------------------------------------------------------------------
    // Every tick
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel world = NewWorld.world(server);
        if (world == null || world.players().isEmpty()) return;
        Site site = Noonday.site(server);
        if (site == null) return;
        if (kept(server)) people(world, site); else GOOD.clear();
        if (server.getTickCount() % 20 == 11 && world.players().stream().anyMatch(p -> off(site, p.position()) < 140)) keep(world, site);
        if (server.getTickCount() % 10 == 8) tell(world, site);
    }

    private static void people(ServerLevel world, Site site) {
        for (ServerPlayer p : world.players()) {
            double off = off(site, p.position());
            if (off > TowerGeometry.ROUND + 16) { GOOD.remove(p.getUUID()); continue; }
            if (p.isSpectator() || p.isCreative() || !p.isAlive()) continue;
            Vec3 good = GOOD.get(p.getUUID());
            // (Whoever logs in somewhere inside was there already.)
            boolean came = off <= TowerGeometry.KEEP && (good == null ? p.tickCount >= 40 : off(site, good) > TowerGeometry.KEEP);
            // (Nor does a scene the console shows somebody turn them out of it.)
            if (came && !Cutscenes.showing(p) && !Team.enough(world.getServer(), round(world, site), Team.Quest.NOONDAY)) {
                Team.refuse(p, Team.Quest.NOONDAY);
                Vec3 to = good != null ? good : KeepOut.outside(world, box(site), p.position(), TowerGeometry.at(site, new Vec3(20.5, 0, 0)), TowerGeometry.KEEP + 2);
                KeepOut.put(world, p, to, p.getYRot(), Vec3.ZERO);
                GOOD.put(p.getUUID(), to);
            } else GOOD.put(p.getUUID(), p.position());
        }
    }
    /** {@code p} was put at {@code at} by a scene: that is where they belong. */
    static void rightly(ServerPlayer p, Vec3 at) { GOOD.put(p.getUUID(), at); }

    // ------------------------------------------------------------------
    // Its light, for everybody's game
    // ------------------------------------------------------------------

    static NoonLightPayload light(MinecraftServer server, @Nullable Site site) {
        // (Until they have been told what her father's note says, the door is still hot.)
        if (site != null && Reborn.at(server, Beat.AFTER)) return new NoonLightPayload(NoonLightPayload.COOLS, site.origin(), (byte) site.turn().ordinal());
        if (site == null || !holds(server) || !Reborn.from(server, Beat.NOONDAY)) return NoonLightPayload.NONE;
        byte stage = !Reborn.at(server, Beat.RUN) ? NoonLightPayload.SHINES : NoonLightPayload.RUNS;
        return new NoonLightPayload(stage, site.origin(), (byte) site.turn().ordinal());
    }
    static void tell(ServerLevel world, @Nullable Site site) {
        NoonLightPayload now = light(world.getServer(), site);
        for (ServerPlayer p : world.players()) {
            if (now.equals(TOLD.getOrDefault(p.getUUID(), NoonLightPayload.NONE))) continue;
            TOLD.put(p.getUUID(), now);
            PacketDistributor.sendToPlayer(p, now);
        }
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) { TOLD.remove(event.getEntity().getUUID()); GOOD.remove(event.getEntity().getUUID()); }
    /** (A client keeps nothing of a world it has left.) */
    @SubscribeEvent public static void crossed(PlayerEvent.PlayerChangedDimensionEvent event) { TOLD.remove(event.getEntity().getUUID()); GOOD.remove(event.getEntity().getUUID()); }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { lily = null; GOOD.clear(); TOLD.clear(); }

    /** The console has moved the story: what the next look at it finds is put right from there. */
    static void to(MinecraftServer server, Beat beat) {
        DeepHall.stop();
        IronDoor.stop();
        LastRun.over();
        if (beat.before(Beat.RUN)) RebornData.get(server).flag(OPEN, false);
    }

    /** How it stands, for the console and the tests. */
    static String describe(ServerLevel world, Site site) {
        RebornData d = RebornData.get(world.getServer());
        List<String> out = new ArrayList<>();
        out.add(d.flag(BURNT) ? "the reactor room is burnt out, its door shut" : "the reactor room stands");
        out.add(shut(world.getServer()) ? "the way down is shut" : "the way down is open");
        if (d.flag(DARK)) out.add("its lamps are out");
        if (lily != null && !lily.isRemoved()) out.add("Lily is behind the glass at the top");
        return String.join(", ", out);
    }
}

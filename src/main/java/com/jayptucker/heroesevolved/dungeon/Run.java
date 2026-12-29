package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.time.FixedInTime;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** One dungeon standing in the world and what is going on in it now ({@link Dungeons} keeps and ticks it). */
public final class Run {
    /** Ticks a room waits with nobody left in it before it starts again. */
    static final int EMPTY_TICKS = 200;
    /** How far past its door someone is when a room wakes. */
    private static final int WAKES_AT = 3;
    /** How many chunks round a room are held while it is fought: its own, whichever end of it they are at, tick to the last. */
    private static final int HOLDS = 5;
    /** Ticks each row of a gate takes to draw up. */
    private static final int ROW_TICKS = 4;

    public final Dungeon plan;
    public final ServerLevel level;
    /** Where the blueprint's cell 0,0,0 is. */
    public final BlockPos corner;
    final DungeonData.Site site;
    private final Map<String, List<BlockPos>> marks = new HashMap<>();
    private Dungeon.Fight fight;
    private int empty;
    /** Everyone who has fought in the room that is awake, by id: a death undone gives them a new body. */
    private final Set<UUID> fought = new HashSet<>();
    public Set<UUID> fought() { return Set.copyOf(fought); }
    /** Gates drawing up: the room each belongs to, and its age. */
    private final Map<Integer, Integer> rising = new HashMap<>();

    Run(Dungeon plan, ServerLevel level, DungeonData.Site site) {
        this.plan = plan; this.level = level; this.site = site;
        Blueprint blue = Blueprint.load(plan.blueprint());
        corner = site.origin.offset(-blue.anchorX, -blue.anchorY, -blue.anchorZ);
    }

    // ------------------------------------------------------------------ where things are

    /** A blueprint cell in the world. */
    public BlockPos world(int x, int y, int z) { return corner.offset(x, y, z); }
    /** A point in the blueprint's own numbers (a cell's middle is .5) in the world. */
    public Vec3 world(double x, double y, double z) { return Vec3.atLowerCornerOf(corner).add(x, y, z); }
    /** Every cell the blueprint marks {@code marker}, in the world. */
    public List<BlockPos> marked(String marker) {
        return marks.computeIfAbsent(marker, m -> Blueprint.load(plan.blueprint()).markerOffsets(m).stream().map(site.origin::offset).toList());
    }
    /** The room {@code at} is in, or -1. */
    public int room(Vec3 at) {
        BlockPos cell = BlockPos.containing(at).subtract(corner);
        return plan.room(cell.getX(), cell.getY(), cell.getZ());
    }
    /** A room's inside as a box in the world. */
    public AABB box(int room) {
        BoundingBox b = plan.rooms().get(room).inside();
        return new AABB(b.minX(), b.minY(), b.minZ(), b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1).move(Vec3.atLowerCornerOf(corner));
    }
    private String ticket() { return "dungeon:" + plan.name(); }
    /** The furthest room anyone may be in: every gate before it has opened. */
    public int open() { return site.open; }
    public Dungeon.Fight fight() { return fight; }
    /** Every room is won: its last gate leads out. */
    public boolean cleared() { return site.open >= plan.rooms().size(); }

    /** Those standing and fighting in {@code room}. */
    public List<ServerPlayer> fighters(int room) {
        List<ServerPlayer> out = new ArrayList<>();
        AABB box = box(room);
        // Game-test players are not in the level's list, so ask the box as well.
        for (Player p : level.getEntitiesOfClass(Player.class, box.inflate(1)))
            if (p instanceof ServerPlayer s && s.isAlive() && !s.isSpectator() && !s.isCreative() && room(s.position()) == room) out.add(s);
        return out;
    }
    /** Everyone inside it at all. */
    public List<ServerPlayer> inside() {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) if (p.isAlive() && !p.isSpectator() && room(p.position()) >= 0) out.add(p);
        return out;
    }

    // ------------------------------------------------------------------ running it

    void tick() {
        tickGates();
        plan.tick(this);
        if (cleared()) return;
        int room = site.open;
        List<ServerPlayer> here = fighters(room);
        if (!here.isEmpty()) site.touched = level.getGameTime();
        if (fight == null) {
            BoundingBox b = plan.rooms().get(room).inside();
            boolean in = here.stream().anyMatch(p -> p.getX() - corner.getX() >= b.minX() + WAKES_AT);
            if (!in) return;
            // Held for as long as it is fought: with everybody dead or gone its chunks were let go long before the room started again, and
            // whoever unloads with a chunk counted as beaten.
            VillageTickets.hold(level, BlockPos.containing(box(room).getCenter()), ticket(), HOLDS);
            fight = plan.wake(this, room);
            empty = 0;
            if (fight == null) { won(); return; }
        }
        for (ServerPlayer p : here) fought.add(p.getUUID());
        if (!here.isEmpty()) empty = 0;
        // While a death in here can still be undone, nobody has left yet.
        else if (fight != null && !fight.elsewhere() && !FixedInTime.anyReturning(fought) && ++empty >= EMPTY_TICKS) { startAgain(); return; }
        if (fight.lost()) startAgain();
        else if (fight.tick()) won();
    }

    /** The room being fought is won: what it made goes, and its gate draws up. */
    void won() {
        int room = site.open;
        if (cleared()) return;
        end();
        rising.put(room, 0);
        site.open = room + 1;
        site.touched = level.getGameTime();
        for (Dungeon.Side side : plan.sides()) if (side.after() == room)
            for (ServerPlayer p : inside()) p.displayClientMessage(Component.translatable("dungeon.heroesevolved." + side.id() + ".open").withStyle(ChatFormatting.AQUA), true);
        if (cleared()) { site.clearedAt = level.getGameTime(); site.clears++; }
        DungeonData.get(level.getServer()).setDirty();
        Dungeons.sync(level.getServer());
    }

    /** The room being fought starts again from the beginning (nobody is left in it). */
    void startAgain() {
        end();
        empty = 0;
    }

    private void tickGates() {
        if (rising.isEmpty()) return;
        for (int room : List.copyOf(rising.keySet())) {
            int age = rising.merge(room, 1, Integer::sum), row = age / ROW_TICKS;
            if (age % ROW_TICKS != 0) continue;
            boolean more = false;
            for (BoundingBox g : plan.gates(room)) more |= draw(g, row);
            if (!more) rising.remove(room);
        }
    }

    /** Draws row {@code row} (from 1) of a gate up; false once it has none left. */
    private boolean draw(BoundingBox g, int row) {
        int y = g.minY() + row - 1;
        if (y > g.maxY()) return false;
        Sealed.working(() -> {
            for (int x = g.minX(); x <= g.maxX(); x++) for (int z = g.minZ(); z <= g.maxZ(); z++) {
                BlockPos at = world(x, y, z);
                BlockState was = level.getBlockState(at);
                if (was.isAir()) continue;
                level.levelEvent(2001, at, Block.getId(was));
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        });
        Vec3 middle = world((g.minX() + g.maxX() + 1) / 2.0, y, (g.minZ() + g.maxZ() + 1) / 2.0);
        level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.6F, .5F + .08F * row);
        return true;
    }

    /** Whether the gate out of {@code room} stands open all the way. */
    public boolean opened(int room) { return room < site.open && !rising.containsKey(room); }

    /** Builds it whole, every gate shut and every room to be won again. */
    void build() {
        end();
        rising.clear();
        Blueprint blue = Blueprint.load(plan.blueprint());
        AABB all = new AABB(Vec3.atLowerCornerOf(corner), Vec3.atLowerCornerOf(corner).add(blue.width(), blue.height(), blue.depth()));
        for (int cx = corner.getX() >> 4; cx <= corner.getX() + blue.width() >> 4; cx++)
            for (int cz = corner.getZ() >> 4; cz <= corner.getZ() + blue.depth() >> 4; cz++) level.getChunk(cx, cz);
        for (Entity e : level.getEntitiesOfClass(Entity.class, all, e -> !(e instanceof Player) && room(e.position()) >= 0)) e.discard();
        Sealed.working(() -> {
            blue.place(level, site.origin, Rotation.NONE);
            for (int i = 0; i < plan.rooms().size(); i++) {
                for (BoundingBox g : plan.gates(i)) for (int x = g.minX(); x <= g.maxX(); x++) for (int y = g.minY(); y <= g.maxY(); y++) for (int z = g.minZ(); z <= g.maxZ(); z++)
                    level.setBlock(world(x, y, z), plan.gate(i, x, y, z), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            if (!site.built) plan.ground(level, site.origin);
        });
        plan.furnish(this);
        site.built = true;
        site.open = 0;
        site.clearedAt = -1;
        DungeonData.get(level.getServer()).setDirty();
    }

    /** The fight going on, if any, is over, won or not: what it made goes, and no rewind reaches back across it. */
    void end() {
        if (fight != null) {
            fight.stop();
            fight = null;
            AABB box = box(site.open);
            FixedInTime.settle(level, box.getCenter(), box.getSize() + 8, plan.title(), fought);
        }
        VillageTickets.release(ticket());
        fought.clear();
    }
}

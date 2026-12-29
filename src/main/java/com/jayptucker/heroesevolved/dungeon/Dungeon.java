package com.jayptucker.heroesevolved.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * One relic's dungeon as it is designed: its blueprint, its rooms in the order they are fought, and the fight in each
 * (docs/relics-and-dungeons.md). {@link Dungeons} stands it in the world, seals it ({@link Sealed}) and runs it, so a new
 * dungeon is one subclass and a blueprint. Every number here is in the blueprint's own cells.
 */
public abstract class Dungeon {
    /**
     * A room: the cells people may be in ({@code inside}), and the passage out of it ({@code gate}), shut until it is won.
     * The passage counts as the room it leaves.
     */
    public record Room(String id, BoundingBox inside, BoundingBox gate) {
        boolean holds(int x, int y, int z) { return inside.isInside(x, y, z) || gate.isInside(x, y, z); }
    }

    /**
     * A place off a room with nothing to fight in it: its cells ({@code inside}), and the {@code hatch} into it, shut like a
     * gate until room {@code after} is won. It counts as the room past that one, so nobody belongs in it any sooner.
     * Those inside are told as it opens ({@code dungeon.heroesevolved.<id>.open}), and each who finds it what they see there ({@code .found}).
     */
    public record Side(String id, int after, List<BoundingBox> inside, BoundingBox hatch) {
        boolean holds(int x, int y, int z) { return inside.stream().anyMatch(b -> b.isInside(x, y, z)); }
    }

    /** What happens in one room while someone is in it, from the moment it wakes until it is won or everyone is gone. */
    public interface Fight {
        /** One server tick; true once the room is won. */
        boolean tick();
        /** What it made has gone some way that is nobody's doing (its chunk was let go, a command took it): it can't be won any more, and starts again. */
        default boolean lost() { return false; }
        /** Whoever won it is somewhere else for the end of it (a film outside): an empty room doesn't start it again. */
        default boolean elsewhere() { return false; }
        /** Everyone fell or left, or the room is won: what it made is taken away. */
        void stop();
        /** One line for the admin console. */
        String describe();
    }

    /** The saved name and command name ("freighter"). */
    public abstract String name();
    /** Its blueprint, never turned. */
    public abstract String blueprint();
    public abstract ResourceKey<Level> dimension();
    public abstract List<Room> rooms();
    public List<Side> sides() { return List.of(); }
    /** Wakes {@code room} for {@code run}, or null for a room with nothing to fight (it is won by walking into it). */
    public abstract Fight wake(Run run, int room);
    /** What a shut gate (or hatch) is made of, by its cell. */
    public abstract BlockState gate(int room, int x, int y, int z);
    /** Where someone is put who has no better place to be put back to: outside its door. */
    public abstract Vec3 doorstep();

    /** Where its anchor would go with the ground at {@code at}, how good that ground is (higher is better), or null for never. */
    public abstract Double judge(ServerLevel level, BlockPos at);
    public abstract BlockPos anchor(ServerLevel level, BlockPos at);
    /** Fits the land round it once it stands: what holds it up, the way to its door, trees off its deck. */
    public abstract void ground(ServerLevel level, BlockPos origin);

    /** Fills what it holds (books, chests) each time it is built. */
    public void furnish(Run run) {}

    /**
     * Keeps somebody out for a reason of its own (a story that hasn't got this far): where it has just put {@code p}, or null to
     * let them be. {@code good} is where they last rightly stood round here, or null if they have only just come.
     */
    public @org.jetbrains.annotations.Nullable Vec3 bars(Run run, net.minecraft.server.level.ServerPlayer p, @org.jetbrains.annotations.Nullable Vec3 good) { return null; }

    /** Something it does all the time somebody is near, whether or not a room is being fought: called every tick, before the rooms'. */
    public void tick(Run run) {}
    /** Whether Endborn of it may be about now: with nothing going on in it, they go. */
    public boolean busy(Run run) { return run.fight() != null; }
    /** Whether it may stand yet: until then its place is only kept for it, and there is nothing there to be seen. */
    public boolean stands(ServerLevel level) { return true; }
    /** Whether the story wants it standing though nobody has come near it yet. */
    public boolean wanted(ServerLevel level) { return false; }
    /** What its place is looked for round: the first person in its world, unless it has something better. */
    public Vec3 about(ServerLevel level) { return level.players().getFirst().position(); }

    /** Who is fought in it, in a sentence ("the fight with ... is over"). */
    public abstract Component title();
    /** Said once to someone who walks in. */
    public abstract Component welcome();

    /** The room holding a cell, or -1 for none (a wall, or outside). */
    public final int room(int x, int y, int z) {
        List<Room> rooms = rooms();
        for (int i = 0; i < rooms.size(); i++) if (rooms.get(i).holds(x, y, z)) return i;
        for (Side side : sides()) if (side.holds(x, y, z)) return side.after() + 1;
        return -1;
    }

    /** What lies off a room at this cell, or null. */
    final Side side(int x, int y, int z) {
        for (Side side : sides()) if (side.holds(x, y, z)) return side;
        return null;
    }

    /** What opens as {@code room} is won: its own gate, and the hatches of what lies off it. */
    final List<BoundingBox> gates(int room) {
        List<BoundingBox> gates = new java.util.ArrayList<>(List.of(rooms().get(room).gate()));
        for (Side side : sides()) if (side.after() == room) gates.add(side.hatch());
        return gates;
    }
}

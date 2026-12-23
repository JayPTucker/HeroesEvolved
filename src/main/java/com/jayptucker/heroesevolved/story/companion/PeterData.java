package com.jayptucker.heroesevolved.story.companion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * What the world remembers of Peter after the way back: whether he was taken home yet, who took him, which entity he is
 * (one Peter per world), and where he was last seen and where home is, so the console can say where he is with his chunk
 * unloaded and {@link PeterHome} can bring him back if he is ever killed.
 * <p>
 * Beating Sylar on the way back always saves him (the user, December 23, 2026: "I want to make it to where we save peter
 * regardless"). Before that a vote could leave him on the street: an old save's {@code LEFT} loads as {@link Fate#NONE},
 * and a world whose trip was won without him is owed him ({@link #checkOld}).
 */
public final class PeterData extends SavedData {
    public enum Fate { NONE, TAKEN }
    /** Taken, and not yet landed: {@code HOME} from a trip nobody was left standing on, {@code LATE} for an old world owed him. */
    enum Arriving { NO, HOME, LATE }

    private Fate fate = Fate.NONE;
    private final List<UUID> savers = new ArrayList<>();
    private @Nullable UUID peter;
    private ResourceKey<Level> world = Level.OVERWORLD, homeWorld = Level.OVERWORLD;
    private @Nullable BlockPos at, home;
    private boolean bed;
    private String order = "";
    private @Nullable UUID leader;
    /** Killed (only /kill and the like can), or an actor plays him in Sylar's death (endgame/Reckoning): he is brought back at home. */
    private boolean dead;
    /** Gone into the black hole with the party (endgame/Reckoning): nowhere in this world, until the console brings him back. */
    private boolean crossed;
    private Arriving arriving = Arriving.NO;
    /** Whether this world was looked at once for a trip won without him. Checked soon after the update, never again. */
    private boolean checkedOld;

    public static PeterData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(PeterData::new, PeterData::load), "heroesevolved_peter");
    }

    /** The data for the world {@code entity} is in; a client-side or serverless entity gets a throwaway copy. */
    static PeterData of(Entity entity) {
        MinecraftServer server = entity.getServer();
        return server == null ? new PeterData() : get(server);
    }

    public Fate fate() { return fate; }

    /**
     * Whether the way back took Peter home: the world remembers it so (the Last Day's film for anyone who plays it after,
     * Claire's note and her log, Sylar at the End). False with no server.
     */
    public static boolean taken(@Nullable MinecraftServer server) { return server != null && get(server).fate == Fate.TAKEN; }
    public List<UUID> savers() { return List.copyOf(savers); }
    public @Nullable UUID peter() { return peter; }
    public ResourceKey<Level> world() { return world; }
    public @Nullable BlockPos at() { return at; }
    public ResourceKey<Level> homeWorld() { return homeWorld; }
    public @Nullable BlockPos home() { return home; }
    public boolean hasBed() { return bed; }
    public String order() { return order; }
    public @Nullable UUID leader() { return leader; }
    boolean dead() { return dead; }
    /** Whether the black hole took him: he is still the Peter they took home, but he isn't in this world any more. */
    public boolean crossed() { return crossed; }
    /** Taken, with nobody to land beside yet: he lands once one of the people who took him is standing somewhere he can. */
    Arriving arriving() { return arriving; }
    boolean checkedOld() { return checkedOld; }
    void checkOld() { checkedOld = true; setDirty(); }

    /** Taken home by {@code by}, as {@code entity}. */
    void taken(List<UUID> by, UUID entity) {
        fate = Fate.TAKEN;
        savers.clear();
        savers.addAll(by);
        peter = entity;
        dead = crossed = false;
        arriving = Arriving.NO;
        setDirty();
    }

    /** Taken by {@code by}, {@code holder} first, with nobody to land beside yet. */
    void arriving(List<UUID> by, @Nullable UUID holder, Arriving how) {
        remembered(by);
        leader = holder;
        arriving = how;
        setDirty();
    }

    /**
     * The console's Remember taken: the world remembers that {@code by} took him home (the Last Day's film, Claire's books,
     * Sylar at the End), with no Peter placed yet (Bring Peter here places him, keeping these savers).
     */
    void remembered(List<UUID> by) {
        fate = Fate.TAKEN;
        savers.clear();
        savers.addAll(by);
        peter = null;
        dead = crossed = false;
        arriving = Arriving.NO;
        setDirty();
    }

    /** {@code c} moved, was ordered, or was given a bed: remembered for the console. */
    void changed(CompanionEntity c) {
        if (peter != null && !peter.equals(c.getUUID())) return;
        world = c.level().dimension();
        at = c.blockPosition();
        homeWorld = c.homeWorld();
        home = c.home();
        bed = c.bed() != null;
        order = c.order().name();
        leader = c.leader();
        setDirty();
    }

    /** Out of the world and coming back at home, still following whoever he followed. */
    void died() { dead = true; setDirty(); }
    /** Killed: back at home shortly, and staying there, as a player respawns. */
    void killed() { order = CompanionEntity.Order.HOME.name(); leader = null; died(); }
    void respawned(UUID entity) { peter = entity; dead = false; setDirty(); }

    /** The black hole took him (his home is kept, for the console bringing him back). */
    void cross() {
        crossed = true;
        dead = false;
        arriving = Arriving.NO;
        peter = null;
        at = null;
        setDirty();
    }

    /** Out of the black hole again (the console's reset of it): back at home shortly, as after a death. */
    void back() { crossed = false; dead = true; setDirty(); }

    /** The console's reset: no Peter, as if the way back had never reached him. */
    void reset() {
        fate = Fate.NONE;
        savers.clear();
        peter = null;
        at = home = null;
        bed = false;
        order = "";
        leader = null;
        dead = crossed = false;
        arriving = Arriving.NO;
        checkedOld = true;
        setDirty();
    }

    public static PeterData load(CompoundTag tag, HolderLookup.Provider registries) {
        PeterData d = new PeterData();
        // ("LEFT", from before he was always saved, is nobody taken yet: the world is owed him.)
        try { d.fate = Fate.valueOf(tag.getString("fate")); } catch (IllegalArgumentException e) { d.fate = Fate.NONE; }
        try { d.arriving = Arriving.valueOf(tag.getString("arriving")); } catch (IllegalArgumentException e) { d.arriving = Arriving.NO; }
        d.checkedOld = tag.getBoolean("checked_old");
        for (Tag t : tag.getList("savers", Tag.TAG_INT_ARRAY)) d.savers.add(NbtUtils.loadUUID(t));
        if (tag.hasUUID("peter")) d.peter = tag.getUUID("peter");
        d.world = world(tag.getString("world"));
        d.homeWorld = world(tag.getString("home_world"));
        d.at = NbtUtils.readBlockPos(tag, "at").orElse(null);
        d.home = NbtUtils.readBlockPos(tag, "home").orElse(null);
        d.bed = tag.getBoolean("bed");
        d.order = tag.getString("order");
        if (tag.hasUUID("leader")) d.leader = tag.getUUID("leader");
        d.dead = tag.getBoolean("dead");
        d.crossed = tag.getBoolean("crossed");
        return d;
    }

    private static ResourceKey<Level> world(String id) {
        ResourceLocation r = ResourceLocation.tryParse(id);
        return r == null || id.isEmpty() ? Level.OVERWORLD : ResourceKey.create(Registries.DIMENSION, r);
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("fate", fate.name());
        tag.putString("arriving", arriving.name());
        tag.putBoolean("checked_old", checkedOld);
        ListTag list = new ListTag();
        for (UUID id : savers) list.add(NbtUtils.createUUID(id));
        tag.put("savers", list);
        if (peter != null) tag.putUUID("peter", peter);
        tag.putString("world", world.location().toString());
        tag.putString("home_world", homeWorld.location().toString());
        if (at != null) tag.put("at", NbtUtils.writeBlockPos(at));
        if (home != null) tag.put("home", NbtUtils.writeBlockPos(home));
        tag.putBoolean("bed", bed);
        tag.putString("order", order);
        if (leader != null) tag.putUUID("leader", leader);
        tag.putBoolean("dead", dead);
        tag.putBoolean("crossed", crossed);
        return tag;
    }
}

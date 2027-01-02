package com.jayptucker.heroesevolved.story.claire;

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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * What the world remembers of Claire after the way back (docs/volume-one/way-back-plan.md, "The story to the flare"): where her
 * story stands ({@link Stage}), when her broken call comes and who it was beside, who has heard it, who had their Wither
 * lives given back for her fight, who freed her, and (once she is home) which entity she is and where she lives, as
 * {@code story/companion/PeterData} keeps for Peter.
 */
public final class ClaireData extends SavedData {
    /**
     * NONE: Sylar hasn't taken her (nobody has won the way back). CALLING: her call is due or on the air. CAGED: she
     * hangs in the Wither's Ossuary, in every fight until one is won. FREED: she is home.
     */
    public enum Stage { NONE, CALLING, CAGED, FREED }

    private Stage stage = Stage.NONE;
    /** The game tick her call begins (-1: not set), and the tick it began on (-1: not yet on the air). */
    private long callAt = -1, onAir = -1;
    /** Who the call was beside: its breach opened by them. */
    private @Nullable UUID anchor;
    private String anchorName = "";
    /** Where her signal's breach opened (null: none of its own, she was already in a fight). */
    private @Nullable BlockPos breach;
    private ResourceKey<Level> breachWorld = Level.OVERWORLD;
    /** The way it faces, so that one opened there again is the same. */
    private float breachFacing;
    private final Set<UUID> heard = new LinkedHashSet<>(), refreshed = new LinkedHashSet<>();
    private final List<UUID> savers = new ArrayList<>();
    // Claire at home: as PeterData keeps for Peter.
    private @Nullable UUID claire;
    private ResourceKey<Level> world = Level.OVERWORLD, homeWorld = Level.OVERWORLD;
    private @Nullable BlockPos at, home;
    private boolean bed, dead;
    private String order = "";
    private @Nullable UUID leader;
    /** Freed, and not yet landed home beside her leader (she lands once they are out of the Ossuary). */
    private boolean arriving;
    /** Gone into the black hole with the party (endgame/Reckoning): nowhere in this world, until the console brings her back. */
    private boolean crossed;
    /**
     * Whether this world was looked at once for a trip won before Claire's story existed, and whether her call is owed to
     * it (it comes once someone is online). Checked on the world's first tick after the update, never again.
     */
    private boolean checkedOld, owed;
    /**
     * The game tick Sylar took her out of the Last Day's hall (time/wayback/WayBackTheft), -1 if he hasn't in this world.
     * Ask {@link ClaireStory#stolen}, which also counts a world whose story got past it some other way.
     */
    private long stolenAt = -1;

    public static ClaireData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(ClaireData::new, ClaireData::load), "heroesevolved_claire");
    }

    public Stage stage() { return stage; }
    /** Whether she hangs in the Wither's cage now (every fight from her call until one is won). */
    public boolean caged() { return stage == Stage.CAGED; }
    public boolean freed() { return stage == Stage.FREED; }
    public long callAt() { return callAt; }
    public long onAir() { return onAir; }
    public @Nullable UUID anchor() { return anchor; }
    public String anchorName() { return anchorName; }
    public @Nullable BlockPos breach() { return breach; }
    public ResourceKey<Level> breachWorld() { return breachWorld; }
    public float breachFacing() { return breachFacing; }
    public boolean heard(UUID id) { return heard.contains(id); }
    public boolean refreshed(UUID id) { return refreshed.contains(id); }
    public List<UUID> savers() { return List.copyOf(savers); }
    public @Nullable UUID claire() { return claire; }
    public ResourceKey<Level> world() { return world; }
    public @Nullable BlockPos at() { return at; }
    public ResourceKey<Level> homeWorld() { return homeWorld; }
    public @Nullable BlockPos home() { return home; }
    public boolean hasBed() { return bed; }
    public String order() { return order; }
    public @Nullable UUID leader() { return leader; }
    public boolean dead() { return dead; }
    public boolean arriving() { return arriving; }
    /** Whether the black hole took her: still the Claire they freed, but not in this world any more. */
    public boolean crossed() { return crossed; }
    public long stolenAt() { return stolenAt; }
    /** Sylar took her from the hall at {@code tick} (only the first time counts). */
    void steal(long tick) { if (stolenAt < 0) { stolenAt = tick; setDirty(); } }
    boolean checkedOld() { return checkedOld; }
    boolean owed() { return owed; }
    void checkOld(boolean owe) { checkedOld = true; owed = owe; setDirty(); }

    /** Her call is due at {@code tick}, beside {@code by}. A call already made (or a freed Claire) stays as it is. */
    void schedule(long tick, @Nullable UUID by, String name) {
        if (stage != Stage.NONE) return;
        owed = false;
        checkedOld = true;
        stage = Stage.CALLING;
        callAt = tick;
        onAir = -1;
        anchor = by;
        anchorName = name == null ? "" : name;
        setDirty();
    }

    /** The call is on the air (its first beat). */
    void onAir(long tick) { onAir = tick; setDirty(); }
    /** The call is moved to {@code tick} (nobody online when it was due, or the console). */
    void moveCall(long tick) { callAt = tick; onAir = -1; setDirty(); }
    void anchor(@Nullable UUID by, String name) { anchor = by; anchorName = name == null ? "" : name; setDirty(); }

    /** {@code id} heard her call (live, or caught up on at login). */
    boolean hear(UUID id) { boolean added = heard.add(id); if (added) setDirty(); return added; }

    /** Her call ended: she is in the Wither's cage, and its breach (if her signal opened one) is at {@code pos}. */
    void caged(@Nullable ResourceKey<Level> dimension, @Nullable BlockPos pos) { caged(dimension, pos, 0); }
    void caged(@Nullable ResourceKey<Level> dimension, @Nullable BlockPos pos, float facing) {
        stage = Stage.CAGED;
        breach = pos;
        breachFacing = facing;
        if (dimension != null) breachWorld = dimension;
        setDirty();
    }

    /** {@code id}'s Wither lives were given back for her fight. */
    public boolean refresh(UUID id) { boolean added = refreshed.add(id); if (added) setDirty(); return added; }

    /** A won fight freed her: {@code by} saved her, and she comes home with {@code first}. */
    void freed(List<UUID> by, @Nullable UUID first) {
        stage = Stage.FREED;
        savers.clear();
        savers.addAll(by);
        breach = null;
        arriving = true;
        crossed = false;
        leader = first;
        setDirty();
    }

    /** Freed with nobody to land beside (previews, checks and tests that start at the End). */
    public void freedOffstage() {
        stage = Stage.FREED;
        callAt = onAir = -1;
        breach = null;
        arriving = false;
        setDirty();
    }

    // ---- Claire at home ----

    void placed(UUID entity) { claire = entity; dead = arriving = crossed = false; setDirty(); }
    /** Out of the world and coming back at home, still following whoever she followed. */
    void died() { dead = true; setDirty(); }
    /** Killed: back at home shortly, and staying there, as a player respawns. */
    void killed() { order = com.jayptucker.heroesevolved.story.companion.CompanionEntity.Order.HOME.name(); leader = null; died(); }

    /** The black hole took her (her home is kept, for the console bringing her back). */
    void cross() {
        crossed = true;
        dead = arriving = false;
        claire = null;
        at = null;
        setDirty();
    }

    /** Out of the black hole again (the console's reset of it): back at home shortly, as after a death. */
    void back() { crossed = false; dead = true; setDirty(); }

    /** {@code c} moved, was ordered, or was given a bed: remembered for the console. */
    public void changed(com.jayptucker.heroesevolved.story.companion.CompanionEntity c) {
        if (claire != null && !claire.equals(c.getUUID())) return;
        world = c.level().dimension();
        at = c.blockPosition();
        homeWorld = c.homeWorld();
        home = c.home();
        bed = c.bed() != null;
        order = c.order().name();
        leader = c.leader();
        setDirty();
    }

    /** The console's reset: Sylar never took her. */
    void reset() {
        owed = false;
        checkedOld = true;
        stage = Stage.NONE;
        callAt = onAir = -1;
        anchor = null;
        anchorName = "";
        breach = null;
        heard.clear();
        refreshed.clear();
        savers.clear();
        claire = null;
        at = home = null;
        bed = dead = false;
        order = "";
        leader = null;
        arriving = crossed = false;
        stolenAt = -1;
        setDirty();
    }

    public static ClaireData load(CompoundTag tag, HolderLookup.Provider registries) {
        ClaireData d = new ClaireData();
        try { d.stage = Stage.valueOf(tag.getString("stage")); } catch (IllegalArgumentException e) { d.stage = Stage.NONE; }
        d.checkedOld = tag.getBoolean("checked_old");
        d.owed = tag.getBoolean("owed");
        d.callAt = tag.contains("call_at") ? tag.getLong("call_at") : -1;
        d.onAir = tag.contains("on_air") ? tag.getLong("on_air") : -1;
        if (tag.hasUUID("anchor")) d.anchor = tag.getUUID("anchor");
        d.anchorName = tag.getString("anchor_name");
        d.breach = NbtUtils.readBlockPos(tag, "breach").orElse(null);
        d.breachWorld = world(tag.getString("breach_world"));
        d.breachFacing = tag.getFloat("breach_facing");
        for (Tag t : tag.getList("heard", Tag.TAG_INT_ARRAY)) d.heard.add(NbtUtils.loadUUID(t));
        for (Tag t : tag.getList("refreshed", Tag.TAG_INT_ARRAY)) d.refreshed.add(NbtUtils.loadUUID(t));
        for (Tag t : tag.getList("savers", Tag.TAG_INT_ARRAY)) d.savers.add(NbtUtils.loadUUID(t));
        if (tag.hasUUID("claire")) d.claire = tag.getUUID("claire");
        d.world = world(tag.getString("world"));
        d.homeWorld = world(tag.getString("home_world"));
        d.at = NbtUtils.readBlockPos(tag, "at").orElse(null);
        d.home = NbtUtils.readBlockPos(tag, "home").orElse(null);
        d.bed = tag.getBoolean("bed");
        d.dead = tag.getBoolean("dead");
        d.order = tag.getString("order");
        if (tag.hasUUID("leader")) d.leader = tag.getUUID("leader");
        d.arriving = tag.getBoolean("arriving");
        d.crossed = tag.getBoolean("crossed");
        d.stolenAt = tag.contains("stolen_at") ? tag.getLong("stolen_at") : -1;
        return d;
    }

    private static ResourceKey<Level> world(String id) {
        ResourceLocation r = ResourceLocation.tryParse(id);
        return r == null || id.isEmpty() ? Level.OVERWORLD : ResourceKey.create(Registries.DIMENSION, r);
    }

    private static ListTag ids(Iterable<UUID> ids) {
        ListTag list = new ListTag();
        for (UUID id : ids) list.add(NbtUtils.createUUID(id));
        return list;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("stage", stage.name());
        tag.putBoolean("checked_old", checkedOld);
        tag.putBoolean("owed", owed);
        tag.putLong("call_at", callAt);
        tag.putLong("on_air", onAir);
        if (anchor != null) tag.putUUID("anchor", anchor);
        tag.putString("anchor_name", anchorName);
        if (breach != null) tag.put("breach", NbtUtils.writeBlockPos(breach));
        tag.putString("breach_world", breachWorld.location().toString());
        tag.putFloat("breach_facing", breachFacing);
        tag.put("heard", ids(heard));
        tag.put("refreshed", ids(refreshed));
        tag.put("savers", ids(savers));
        if (claire != null) tag.putUUID("claire", claire);
        tag.putString("world", world.location().toString());
        tag.putString("home_world", homeWorld.location().toString());
        if (at != null) tag.put("at", NbtUtils.writeBlockPos(at));
        if (home != null) tag.put("home", NbtUtils.writeBlockPos(home));
        tag.putBoolean("bed", bed);
        tag.putBoolean("dead", dead);
        tag.putString("order", order);
        if (leader != null) tag.putUUID("leader", leader);
        tag.putBoolean("arriving", arriving);
        tag.putBoolean("crossed", crossed);
        tag.putLong("stolen_at", stolenAt);
        return tag;
    }
}

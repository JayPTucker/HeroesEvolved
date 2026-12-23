package com.jayptucker.heroesevolved.meteor;

import com.jayptucker.heroesevolved.radio.EmergencyBand;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * One meteor in the sky: a falling star, or a great meteor coming down on a village. Run by {@link Meteors}; what blows
 * strike is its body in the sky ({@link MeteorEntity}), while its health, its path and everything it set going live here,
 * so the body can come and go with the chunks it passes over.
 */
public final class Meteor {
    /**
     * What it is: a lump of Helixite (Starfall's), or a piece of the End's island that came through Sylar's black hole
     * with the players (docs/the-new-world.md): veined with Aerolite, drawn in the End's light, landing as a heap of End
     * stone.
     */
    public enum Kind { HELIXITE, END }

    final int id;
    final ServerLevel level;
    final boolean great;
    Kind kind = Kind.HELIXITE;
    final Vec3 start;
    Vec3 land;
    final int fall;
    int elapsed;
    /** Whether something holds it still this tick (stopped time, a Super played on it). */
    boolean held;
    /**
     * How fast it falls this tick (1 its own pace, 0 held still): a telekinetic's grip slows it ({@link MeteorGrips}). Its
     * fall runs on {@link #progress}, so a slowed meteor still lands on the tick its drawing shows.
     */
    float pace = 1;
    float progress;
    /** Where it was first going to land: a grip can steer it only so far from here ({@link MeteorGeometry#steerMost}). */
    final Vec3 aimed;
    /** Telekinetics holding it now, in the order they took hold. */
    final java.util.List<ServerPlayer> grips = new java.util.ArrayList<>();
    /** Supers playing on it now: it hangs still for them ({@link MeteorStrike}). */
    int strikes;
    /** Until when it is white-hot from a firebender's blow, and whose; until when it rings from a sonic one. */
    long hotUntil = -1000, ringingUntil = -1000;
    ServerPlayer heatedBy;
    /** What it can take, and what it has left; how many pieces it has shed; the strength of the party it was raised for. */
    float maxHealth, health;
    int shed;
    float weight;
    /** When the second it is being struck in began, and what has come off it in that second ({@link MeteorGeometry#secondCap}). */
    long secondStart = -1000;
    float secondTaken;
    /** Who has struck it, and how much each took off: a village thanks whoever did most. */
    final Map<ServerPlayer, Float> struckBy = new LinkedHashMap<>();
    /** The quake user who braced the ground for its landing, in its last {@link MeteorGeometry#BRACE_LEAD} ticks. */
    ServerPlayer bracedBy;
    /** Its body in the sky, while it is over loaded ground. */
    MeteorEntity body;
    long lastHitShown = -1000;
    /** What a great meteor's village had standing where it lands, to rebuild if it survives. */
    com.jayptucker.heroesevolved.village.Rebuild.Site site;
    /** A great meteor's village: its bell, who belongs, who died. */
    final BlockPos bell;
    final Set<UUID> village = new LinkedHashSet<>();
    final Set<UUID> dead = new HashSet<>();
    /** Players already told what they can do about it. */
    final Set<UUID> taught = new HashSet<>();
    EmergencyBand.Call call;
    final ServerBossEvent bar;
    long nextShout = -1000;
    int shouts;

    Meteor(int id, ServerLevel level, boolean great, Vec3 start, Vec3 land, int fall, BlockPos bell) {
        this.id = id; this.level = level; this.great = great; this.start = start; this.land = land; this.fall = Math.max(1, fall);
        this.aimed = land;
        this.bell = bell;
        maxHealth = health = MeteorGeometry.health(great);
        bar = new ServerBossEvent(Component.literal("Great meteor"), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10);
        bar.setDarkenScreen(false);
    }

    public int id() { return id; }
    public boolean great() { return great; }
    public Kind kind() { return kind; }
    public Vec3 land() { return land; }
    public Vec3 start() { return start; }
    public BlockPos bell() { return bell; }
    public int fall() { return fall; }
    public int elapsed() { return elapsed; }
    public int left() { return Math.max(0, fall - elapsed); }
    public boolean held() { return held; }
    public float pace() { return pace; }
    public Vec3 aimed() { return aimed; }
    public java.util.List<ServerPlayer> grips() { return java.util.List.copyOf(grips); }
    /** White-hot from a firebender's blow, so a cryokinetic's can shatter it; ringing from a sonic one, so it cracks. */
    /** The world whose sky it is in: ask before matching places, since another world has the same coordinates. */
    public ServerLevel level() { return level; }
    public boolean hot() { return level.getGameTime() < hotUntil; }
    public boolean ringing() { return level.getGameTime() < ringingUntil; }
    public EmergencyBand.Call call() { return call; }
    public boolean inVillage(Entity e) { return village.contains(e.getUUID()); }
    public int villageSize() { return village.size(); }
    public float health() { return health; }
    public float maxHealth() { return maxHealth; }
    public int shed() { return shed; }
    /** Its body in the sky, or null while it is over ground that isn't loaded. */
    public MeteorEntity body() { return body; }

    /** How much of the rock is left (0 to 1). */
    public float mass() { return maxHealth <= 0 ? 0 : Math.max(0, Math.min(1, health / maxHealth)); }

    /** How much of its fall it has come. */
    public float fallen() { return elapsed / (float) fall; }

    /** Where it is in the sky now ({@link MeteorGeometry#position}, as drawn). */
    public Vec3 sky() { return MeteorGeometry.position(start, land, fallen(), kind == Kind.END); }

    /** How high it is over where it lands. */
    public double height() { return sky().y - land.y; }

    /** Whoever took the most off it (still here), or null: who a village thanks. */
    public ServerPlayer credit() {
        ServerPlayer best = null;
        float most = 0;
        for (Map.Entry<ServerPlayer, Float> e : struckBy.entrySet())
            if (!e.getKey().isRemoved() && e.getValue() > most) { best = e.getKey(); most = e.getValue(); }
        return best;
    }

    /** Members of its village not seen dying. */
    public int alive() {
        int n = 0;
        for (UUID id : village) {
            if (dead.contains(id)) continue;
            Entity e = level.getEntity(id);
            if (e == null || e.isAlive()) n++;
        }
        return n;
    }
}

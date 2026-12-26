package com.jayptucker.heroesevolved.cryo;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Something stopped halfway through what it was doing, with all of it still in there ({@link Stills} keeps them). */
public final class Still {
    /** Who or what is in the ice. {@code FALL} is a snow angel: a fall, left lying. */
    public enum Kind { FOE, BLOW, SHOT, THING, SPEED, FALL }
    /** What it was in the middle of. {@code NONE}: clear ice. */
    public enum Act { NONE, RUN, SHOOT, FUSE, SWING, FLY }

    public final int id;
    public final ServerPlayer owner;
    public final ServerLevel level;
    public final Kind kind;
    public final Act act;
    /** The body, shot or thing in it; null for a blow, a block of speed or a snow angel. */
    public final Entity held;
    /** Whoever was doing it: the foe itself, whoever swung or whoever shot. May be gone by now. */
    public final Entity source;
    /** The middle of its underside. */
    Vec3 at;
    /** The way it will go, a unit vector. */
    Vec3 way;
    /** How fast it was going, in blocks a tick, and what it would have done. */
    double pace;
    float blow;
    float width, height;
    long until;
    /** How it is sliding. */
    Vec3 slide = Vec3.ZERO;
    /** Struck, and going on this tick. */
    long cracks = -1;
    double harder = 1;
    /** The wall it is stuck in, if it is in one: it keeps as long as that does. */
    Object wall;
    /** Whoever shoved it last, and how many times running it has changed hands. */
    ServerPlayer shoved;
    int volley;
    /** Nobody but a Dead Calm or an Absolute Zero counts it against their limit. */
    boolean spare;
    boolean gravity, turned;
    /** It stuck in a wall, and has been turned to point back out of the front. */
    boolean stuck;

    Still(int id, ServerPlayer owner, Kind kind, Act act, Entity held, Entity source, Vec3 at, Vec3 way, double pace, float blow, float width, float height) {
        this.id = id; this.owner = owner; this.level = owner.serverLevel(); this.kind = kind; this.act = act; this.held = held; this.source = source;
        this.at = at; this.way = way.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : way.normalize(); this.pace = pace; this.blow = Math.min(CryoGeometry.CAP, blow); this.width = width; this.height = height;
    }

    public Vec3 at() { return at; }
    public Vec3 way() { return way; }
    public double pace() { return pace; }
    public float blow() { return blow; }
    public long until() { return until; }
    public Vec3 middle() { return at.add(0, height * .5, 0); }
    public AABB box() { return new AABB(at.x - width * .5, at.y, at.z - width * .5, at.x + width * .5, at.y + height, at.z + width * .5); }
    public boolean clear() { return act == Act.NONE; }
    public LivingEntity foe() { return kind == Kind.FOE && held instanceof LivingEntity t ? t : null; }
}

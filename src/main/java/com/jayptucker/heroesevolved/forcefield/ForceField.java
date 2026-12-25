package com.jayptucker.heroesevolved.forcefield;

import com.jayptucker.heroesevolved.combo.TrueBlue;
import com.jayptucker.heroesevolved.forcefield.FieldGeometry.Shape;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.FieldTouchPayload;
import com.jayptucker.heroesevolved.network.FieldsPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One force field as the server keeps it: its shape, whether it stands, how much of it the beam has burnt, and who is rightly
 * inside. {@link Fields} asks it every question; what it belongs to ({@link StoryField}, {@link GeneratorField}) says when it
 * should stand and who may walk through it.
 *
 * <p>Only {@link #burn} takes it down by force, and only True Blue calls that.</p>
 */
public abstract class ForceField {
    private static int ids;

    /** {@code OPEN}: not there. {@code SHUTTING}: seen closing, and stops nobody yet. {@code SHUT}: nothing crosses it. */
    public enum State { OPEN, SHUTTING, SHUT }

    final int id = ++ids;
    final ServerLevel level;
    private Shape shape;
    private State state = State.OPEN;
    /** When it last changed, by the level's clock; long ago for one that has never stood. */
    private long since = -1000;
    /** Whether it is open because it was torn. */
    private boolean torn;
    /** Skins the beam has gone through, parts of one too; when it last did, and where. */
    private float burnt;
    private long burntAt = -1000;
    private Vec3 hit = Vec3.ZERO;

    /** Whoever was inside when it shut, or has come in rightly since; and where each body outside it last was. */
    final Set<UUID> in = new HashSet<>();
    final Map<UUID, Vec3> outside = new HashMap<>();
    /** What lies about inside (items, experience) and where: it stays in, as what is in {@link #outside} stays out. */
    final Map<UUID, Vec3> lying = new HashMap<>();
    /** What it can't stop but has seen come in (another mod's moving machinery, say): that still acts from outside. */
    final Set<UUID> foreign = new HashSet<>();
    /** The mods whose things have lately been used outside it, and until which of the level's ticks what their own clocks do in here is put down to that ({@link Act#setGoing}). */
    final Map<String, Long> going = new ConcurrentHashMap<>();
    /** Those of them that somebody has used, not only left standing there ({@link Act#looks}). */
    final Map<String, Long> used = new ConcurrentHashMap<>();

    ForceField(ServerLevel level, Shape shape) { this.level = level; this.shape = shape; }

    // ------------------------------------------------------------------
    // What it belongs to says
    // ------------------------------------------------------------------

    abstract int skins();
    /** Its light, as a colour. */
    abstract int colour();
    /** Whether {@code e} walks through it, both ways. (Whoever is inside may always walk out.) */
    abstract boolean passes(Entity e);
    /** Whether it stops monsters, animals, carts and the like as well as people and shots. */
    abstract boolean stopsBodies();
    /** Said to {@code p}, who has come up against it. */
    abstract void told(ServerPlayer p);
    /** The last skin has gone. */
    abstract void broken(TrueBlue.Run by);
    /** Where somebody is put who was never seen outside it. */
    Vec3 doorstep(ServerPlayer p) {
        Vec3 out = shape.surface(p.position(), 1.5);
        return new Vec3(out.x, Math.max(out.y, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(out.x), (int) Math.floor(out.z))), out.z);
    }

    // ------------------------------------------------------------------
    // What it is
    // ------------------------------------------------------------------

    public final ServerLevel level() { return level; }
    public final Shape shape() { return shape; }
    public final State state() { return state; }
    /** Whether nothing crosses it now. */
    public final boolean shut() { return state == State.SHUT; }
    /** Whether it is there to be seen: shut, or shutting. */
    public final boolean standing() { return state != State.OPEN; }
    public final float burnt() { return burnt; }
    /** The shape of the outermost skin it has left: what the beam meets. */
    final Shape front() { return shape.smaller(Math.floor(burnt) * FieldGeometry.GAP); }
    final long now() { return level.getGameTime(); }

    // ------------------------------------------------------------------
    // Up and down
    // ------------------------------------------------------------------

    /** It is meant to stand, or not: it shuts or draws aside if it isn't doing that already. */
    final void stands(boolean wanted) {
        if (wanted == standing()) return;
        state = wanted ? State.SHUTTING : State.OPEN;
        since = now();
        torn = false;
        burnt = 0;
        Vec3 at = near(shape.crown());
        if (wanted) {
            sound(at, SoundEvents.BEACON_ACTIVATE, 2.4F, .5F);
            sound(at, SoundEvents.AMETHYST_BLOCK_RESONATE, 3, .5F);
        } else sound(at, SoundEvents.BEACON_DEACTIVATE, 2.4F, .6F);
    }
    /** It stands already, and has for a while: a world that was just loaded. */
    final void stood() {
        state = State.SHUT;
        since = now() - 1000;
        torn = false;
        settle();
    }
    /** A new shape. If it stands, it has to shut again round it. */
    final void reshape(Shape now) {
        if (shape.equals(now)) return;
        shape = now;
        forget();
        if (!standing()) return;
        state = State.SHUTTING;
        since = now();
        burnt = 0;
    }

    private void forget() { in.clear(); outside.clear(); lying.clear(); foreign.clear(); }
    /** Whoever it has shut round is rightly in there. */
    private void settle() {
        forget();
        for (Entity e : level.getEntities((Entity) null, shape.box(), e -> shape.holds(e.position()))) in.add(e.getUUID());
    }

    /**
     * Whether whoever's turn {@code act} is takes it from inside. A person counts as inside only if they may be there (they are put
     * back once a tick, and a blow struck before that is still one from outside); what was seen coming in acts from outside.
     */
    final boolean inside(Act act) {
        boolean there = shape.holds(act.from);
        if (act.who instanceof Player p) return (there || shape.holds(p.position())) && (in.contains(p.getUUID()) || passes(p));
        return there && (act.who == null || !foreign.contains(act.who.getUUID()));
    }

    /** Every tick, before anything asks it anything. */
    void tick() {
        long now = now();
        if (!going.isEmpty()) {
            going.values().removeIf(until -> until < now);
            used.values().removeIf(until -> until < now);
        }
        if (state == State.SHUTTING && now - since >= FieldGeometry.SHUTS) {
            state = State.SHUT;
            settle();
            sound(near(shape.crown()), SoundEvents.AMETHYST_BLOCK_CHIME, 3, .5F);
        }
        if (state == State.SHUT && burnt > 0 && now - burntAt > FieldGeometry.HEALS_AFTER) burnt = Math.max(0, burnt - 1F / FieldGeometry.GROWS);
    }

    // ------------------------------------------------------------------
    // The beam
    // ------------------------------------------------------------------

    /** Whether the beam of these two stops at it: not where it is their own, which they walk through. */
    boolean stops(TrueBlue.Run run) { return shut() && !(passes(run.aurora) || passes(run.sunborn)); }

    /** One tick of True Blue on it at {@code at}. */
    final void burn(TrueBlue.Run run, Vec3 at) {
        if (!shut()) return;
        int had = (int) Math.floor(burnt + 1e-4);
        burnt += 1F / FieldGeometry.BURNS;
        burntAt = now();
        hit = at;
        int gone = (int) Math.floor(burnt + 1e-4);
        if (gone >= skins()) {
            tear(at);
            broken(run);
        } else if (gone > had) {
            sound(at, SoundEvents.GLASS_BREAK, 2.4F, .5F);
            sound(at, SoundEvents.AMETHYST_CLUSTER_BREAK, 2.4F, .5F);
            CameraShakePayload.sendAround(level, at, 48, .3F, 8);
        } else if ((now() & 3) == 0) sound(at, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4F, .6F + .7F * (burnt - gone));
    }
    /** It goes, from {@code at} outward, all at once. */
    final void tear(Vec3 at) {
        if (!standing()) return;
        state = State.OPEN;
        since = now();
        torn = true;
        hit = at;
        burnt = 0;
        forget();
        sound(at, SoundEvents.GLASS_BREAK, 4, .4F);
        sound(at, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 4, .55F);
        sound(at, SoundEvents.WARDEN_SONIC_BOOM, 3, .6F);
        CameraShakePayload.sendAround(level, at, 96, .7F, 22);
    }

    // ------------------------------------------------------------------
    // Telling people's games
    // ------------------------------------------------------------------

    /** Whether there is anything of it to be seen: it stands, or has only just gone. */
    final boolean seen() { return standing() || now() - since < 80; }

    final FieldsPayload.Field view(ServerPlayer p) {
        // (In whole ticks of the beam: growing back, it changes only now and then.)
        float shown = Math.round(burnt * FieldGeometry.BURNS) / (float) FieldGeometry.BURNS;
        return new FieldsPayload.Field(id, shape, skins(), colour(), standing(), torn, since, shown, hit, passes(p));
    }
    /** Something has come up against it at {@code at}: everybody near sees it ring there. */
    final void rings(Vec3 at, float strength) {
        FieldTouchPayload touch = new FieldTouchPayload(id, shape.surface(at, 0), strength);
        for (ServerPlayer p : level.players()) if (p.position().distanceToSqr(at) < 96 * 96) PacketDistributor.sendToPlayer(p, touch);
        sound(at, SoundEvents.AMETHYST_BLOCK_CHIME, .5F + .8F * strength, .55F + .1F * level.random.nextFloat());
    }

    final void sound(Vec3 at, SoundEvent sound, float volume, float pitch) { level.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch); }
    /** Where on it the nearest person hears it: a great one is heard all round, not only at its top. */
    private Vec3 near(Vec3 other) {
        ServerPlayer who = null;
        double best = 1e9;
        for (ServerPlayer p : level.players()) { double d = Math.abs(shape.off(p.position())); if (d < best) { best = d; who = p; } }
        return who == null ? other : shape.surface(who.position(), 0);
    }

    /** What the console says of it. */
    @Nullable String burning() { return burnt <= 0 ? null : (int) Math.floor(burnt) + " of " + skins() + " skins burnt through"; }
}

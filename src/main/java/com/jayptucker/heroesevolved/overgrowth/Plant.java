package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.PlantPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Kind;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Soil;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.*;

/**
 * Something an Overgrowth planted. Its growth is the only thing about it that changes by itself: everything else (how
 * tall, how short a leash, how hard it strikes) is worked out from that in {@link GrowthGeometry}. A kind of plant says
 * what it does while it stands ({@link #live}) and what it does when it is picked ({@link #strike}).
 */
public abstract class Plant extends Casts.Cast implements Grown {
    /** Where whoever picked it means it to go: the foe they look at, or the place. */
    public record Aim(ServerPlayer by, LivingEntity foe, Vec3 at) {
        static Aim of(ServerPlayer by) {
            LivingEntity foe = StyleHits.aimed(by, 40, 1);
            return new Aim(by, foe, foe != null ? Casts.centre(foe) : StyleHits.reach(by, by.getEyePosition(), by.getLookAngle(), 32));
        }
        static Aim at(ServerPlayer by, LivingEntity foe) { return new Aim(by, foe, Casts.centre(foe)); }
        Vec3 from(Vec3 at) { Vec3 way = this.at.subtract(at); return way.lengthSqr() < 1e-3 ? by.getLookAngle() : way.normalize(); }
    }

    private static int ids;

    public final int id = ++ids;
    public final Kind kind;
    final int seed;
    Vec3 root, dir;
    double size = 1, growth, rate = 1, hurt;
    LivingEntity on;
    Vec3 off = Vec3.ZERO;
    List<Vec3> path = new ArrayList<>();
    int state;
    /** Whether it is one of those its planter can only keep so many of (the first of a handful is). */
    boolean counts;
    /** A friend has had the first of its nectar. */
    boolean drunk;
    /** Ticks until the rot in it is through, or -1 ({@link ComeUpRoses#rot}). */
    int rots = -1;
    /** Ticks it has been ripe. */
    int ripeFor;
    private int alight;
    private boolean gone;
    Soil soil = Soil.RICH;
    /** The plant it was joined to (Grafting): fed together. */
    Plant graft;
    /** Until when someone's talk, music or tending speeds it. */
    long tendedUntil = -1000;
    final Set<ServerPlayer> seen = new HashSet<>();
    /** Its light is on a friend's road; and the foes who are behind on it, each on their own ({@link BeforeYouKnowIt}). */
    BeforeYouKnowIt.Late late;
    final java.util.Map<ServerPlayer, BeforeYouKnowIt.Late> behind = new java.util.HashMap<>();

    protected Plant(ServerPlayer p, Kind kind, Vec3 root, Vec3 dir) {
        super(p, NewPowers.OVERGROWTH);
        this.kind = kind; this.root = root; this.dir = dir; seed = p.getRandom().nextInt(4096); counts = kind.counted;
    }

    // ---- What it is

    @Override public Kind kind() { return kind; }
    @Override public Vec3 root() { return root; }
    @Override public Vec3 dir() { return dir; }
    @Override public double size() { return size; }
    @Override public double growth() { return growth; }
    @Override public double lived() { return age; }
    @Override public int state() { return state; }
    @Override public int seed() { return seed; }
    @Override public List<Vec3> path() { return path; }
    @Override public Entity on() { return on; }
    @Override public boolean stops(Entity e) { return e instanceof LivingEntity t && Garden.foe(p, t) && !Casts.boss(t); }

    boolean ripe() { return growth >= RIPE; }
    /** Its flowers are open: ripe, and not somewhere that leaves it bare. */
    public boolean blossoming() { return kind.blossoms && ripe() && !is(BARE); }
    /** Whether it drinks from a foe it has hold of. */
    protected boolean drinks() { return on != null && Garden.foe(p, on); }
    /** How far a point is from any of it. */
    double distance(Vec3 to) { return path.isEmpty() ? heart().distanceTo(to) : nearest(path, to).distanceTo(to); }
    /** Where it strikes from, and flowers. */
    Vec3 heart() { return on != null ? seat(on, off, 1) : root; }
    /** What a blow or a shot meets of it. */
    protected List<AABB> body() { Vec3 h = heart(); return List.of(new AABB(h, h).inflate(.4)); }
    /** How long it stands ripe before it withers. */
    protected int stays() { return is(ASLEEP) ? 4 * STAYS : STAYS; }
    protected boolean lasts() { return OvergrowthService.has(p, "let_it_grow"); }

    void set(int flag, boolean on) {
        int now = on ? state | flag : state & ~flag;
        if (now == state) return;
        state = now;
        tell();
    }

    // ---- What it does

    /** One tick of standing there; false once there is nothing left to stand. */
    protected boolean live() { return true; }
    /** It has just become grown (1) or ripe (2). */
    protected void aged(int stage) {}
    /** Picked: goes off toward {@code aim}, {@code k} of how hard it does ripe (more, swollen). */
    protected abstract void strike(Aim aim, double k);
    /** Let go of whatever it held, however it went. */
    protected void let() {}

    @Override protected final boolean loose() { return true; }

    @Override protected final boolean tick() {
        if (gone) return false;
        if (age % 10 == 1) look();
        if (late != null || !behind.isEmpty()) BeforeYouKnowIt.tick(this);
        int before = stage();
        growth += rate;
        for (int s = before + 1; s <= stage(); s++) come(s);
        if (ripe()) {
            ripeFor++;
            if (ripeFor > stays() * (Garden.flare(level) ? .5 : 1) && !lasts()) { wither(0); return false; }
        }
        if (age % 20 == 0 && !near()) { wither(0); return false; }
        if (is(ALIGHT) && burn()) return false;
        if (rots >= 0 && rots-- == 0) { wither(0); return false; }
        return live() && !gone;
    }

    /** Whether its planter is still near enough to keep it. */
    private boolean near() { return distance(p.position()) <= LEFT; }

    private void come(int stage) {
        aged(stage);
        Garden.aged(this, stage);
        speed();
    }

    /** Looks round it: what it stands in, sun or dark, fire. */
    private void look() {
        BlockPos at = below(on != null && kind == Kind.BURR ? on.position() : root);
        if (!level.isLoaded(at)) return;
        // Carried, it has its own ball of earth.
        soil = is(CARRIED) ? Soil.RICH : soil(level.getBlockState(at));
        boolean bare = level.dimension() == Level.NETHER || level.dimension() == Level.END;
        set(BARE, bare);
        set(DIM, !bare && level.getMaxLocalRawBrightness(BlockPos.containing(heart())) < 8);
        speed();
        if (!is(ALIGHT) && Garden.fire(this)) kindle();
    }

    void speed() {
        if (!level.isLoaded(BlockPos.containing(root))) return;
        long now = level.getGameTime();
        boolean snow = level.getBlockState(BlockPos.containing(root)).is(BlockTags.SNOW) || level.getBiome(BlockPos.containing(root)).value().coldEnoughToSnow(BlockPos.containing(root));
        double next = GrowthGeometry.rate(soil, drinks(), now < tendedUntil, snow, Garden.flare(level), stage()) * faster();
        if (kind == Kind.CACTUS) next = 1;
        if (Math.abs(next - rate) < .01) return;
        rate = next;
        tell();
    }
    protected double faster() { return 1; }

    /** Someone is good to it: for a little while it grows twice as fast. */
    void tended(int ticks) { tendedUntil = Math.max(tendedUntil, level.getGameTime() + ticks); speed(); }

    /** One age on, at once (from its planter's own bark, bone meal, or spring itself). False if it is as old as it gets. */
    boolean feed() {
        if (growth >= (is(SWELLS) ? SWOLLEN : RIPE)) return false;
        int before = stage();
        growth = growth < GROWN ? GROWN : growth < RIPE ? RIPE : SWOLLEN;
        for (int s = before + 1; s <= stage(); s++) come(s);
        tell();
        Plant other = graft;
        if (other != null && !other.gone && other.stage() < stage()) other.feed();
        return true;
    }

    // ---- How it goes

    void kindle() {
        if (is(ALIGHT) || gone || level.isRainingAt(BlockPos.containing(heart())) || heart().y < level.getSeaLevel() && level.getFluidState(BlockPos.containing(heart())).is(FluidTags.WATER)) return;
        alight = 0;
        set(ALIGHT, true);
        OvergrowthService.sound(p, heart(), SoundEvents.FIRECHARGE_USE, .5F, 1.2F);
    }
    /** Fire spreads through a garden from plant to plant, and takes three seconds over each. */
    private boolean burn() {
        alight++;
        if (alight == 30) for (Plant other : Garden.near(level, heart(), 3.5)) if (other != this) other.kindle();
        if (alight % 10 == 0) for (LivingEntity t : StyleHits.foes(p, heart(), 1.2)) t.igniteForSeconds(2);
        if (alight < 60) return false;
        if (ripe()) Finds.bornOfFire(this);
        wither(PlantPayload.BURNT);
        return true;
    }

    /** Hacked at by a foe. */
    void hacked(LivingEntity by, double damage) {
        hurt += damage;
        Vec3 at = heart();
        OvergrowthService.show(p, com.jayptucker.heroesevolved.styles.Piece.OG_CHIPS, nearestTo(by.getEyePosition()), at, stage() >= 1 ? 1 : .6, null, stage());
        OvergrowthService.sound(p, at, stage() == 0 ? SoundEvents.CROP_BREAK : SoundEvents.WOOD_HIT, .8F, .9F);
        Garden.harmed(this, by);
        if (hurt >= kind.tough * (1 + stage()) * (NewPowers.grown(OvergrowthService.level(p)) * .5 + .5)) {
            OvergrowthService.sound(p, at, stage() == 0 ? SoundEvents.GRASS_BREAK : SoundEvents.WOOD_BREAK, 1, .8F);
            wither(PlantPayload.CUT);
        }
    }
    Vec3 nearestTo(Vec3 to) {
        Vec3 best = heart();
        double least = Double.MAX_VALUE;
        for (AABB box : body()) {
            Vec3 at = new Vec3(Math.clamp(to.x, box.minX, box.maxX), Math.clamp(to.y, box.minY, box.maxY), Math.clamp(to.z, box.minZ, box.maxZ));
            if (at.distanceToSqr(to) < least) { least = at.distanceToSqr(to); best = at; }
        }
        return best;
    }

    /** Picked: the strike leaves it, and what is left goes brown and falls. */
    void pick(Aim aim, double k) {
        if (gone) return;
        strike(aim, k);
        wither(PlantPayload.PICKED);
    }

    void wither(int how) {
        if (gone) return;
        gone = true;
        let();
        Garden.gone(this, how);
        stop();
    }
    public boolean isGone() { return gone; }

    /** Its cast ended some other way (its planter died, or lost the power). */
    @Override protected final void end() { if (!gone) { gone = true; let(); Garden.gone(this, 0); } }

    // ---- What everyone is told

    PlantPayload payload(ServerPlayer viewer) {
        int wire = (viewer == p ? PlantPayload.OURS : 0) | (Garden.foe(p, viewer) ? PlantPayload.FOE : 0);
        return new PlantPayload(id, wire, p.getId(), kind.ordinal(), seed, root, dir, (float) size, (float) growth, (float) rate, age, state, on == null ? -1 : on.getId(), off, path, (float) BeforeYouKnowIt.seen(this, viewer));
    }
    /** Sends it again to everyone who has it. */
    void tell() { if (!gone && age > 0 || !seen.isEmpty()) for (ServerPlayer v : seen) send(v, payload(v)); }
    /** Only its last {@code n} points. */
    void more(int n) { PlantPayload more = PlantPayload.more(id, root, path.subList(path.size() - n, path.size())); for (ServerPlayer v : seen) send(v, more); }

    static void send(ServerPlayer viewer, PlantPayload payload) {
        if (viewer.connection == null) return;
        try { PacketDistributor.sendToPlayer(viewer, payload); } catch (RuntimeException ignored) { /* a game test's player has nobody behind it */ }
    }
}

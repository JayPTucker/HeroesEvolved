package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The Living Seal's brood (December 2026): its Riftwings, how many it may spew and when, which fighter each hunts, how
 * many dive at once, and the ones that fly home to mend it. Too many bodies is a lock in every phase
 * (combat/BossLocks): clear them, hold them or turn them, and a blade or an arrow does while one stalls after spitting.
 * It grows with the party and with time: each spew is bigger than the last and comes sooner, and between spews it sheds
 * single wings from its wingtips. Its numbers are {@link SealGeometry}'s, which the drawing reads too.
 */
public final class SealBrood {
    /** What an {@code END_BROOD} piece draws (the low bits of its seed; the rest is its fill in ticks). */
    public static final int MARK = 0, SPEW = 1, HOME = 2, GLOB = 3, BURST = 4, MEND = 5;
    public static int seed(int role, int fill) { return role & 7 | Math.clamp(fill, 0, 4095) << 3; }
    public static int seedRole(int seed) { return seed & 7; }
    public static int seedFill(int seed) { return seed >>> 3; }

    private final SealFight seal;
    final List<Riftwing> wings = new ArrayList<>();
    /** The spew it is winding up: where each wing will take wing, and whom it will hunt. */
    private final List<Vec3> planned = new ArrayList<>();
    private final List<ServerPlayer> plannedFor = new ArrayList<>();
    /** The fight's clock when it may spew again: ten seconds into the fight at first. */
    int nextSpew = 200;
    /** When it next sheds a wing between spews; it sheds none until it has spewed once. */
    int nextShed = -1;
    /** How many spews it has made this fight: each is one bigger than the last (SealGeometry.BROOD_SWELL_MAX). */
    int spews;
    private int serial, mended, shed;

    SealBrood(SealFight seal) { this.seal = seal; }

    public int live() { wings.removeIf(w -> !w.isAlive() || w.isRemoved()); return wings.size(); }
    public List<Riftwing> wings() { live(); return List.copyOf(wings); }
    /** Wings gear from other mods adds to each spew: one for each fighter whose gear shrugs off effects, one if weapons overflowed its caps. */
    int gear() {
        var read = seal.e.damage.gear;
        return Math.min(SealGeometry.BROOD_GEAR_MAX, read.proofCount(seal.fighters()) + (read.overgeared() ? 1 : 0));
    }
    int cap() { return SealGeometry.broodCap(seal.fighters().size(), gear()); }
    /** Off cooldown, with room in the sky for more. */
    public boolean ready() { return seal.e.clock >= nextSpew && live() < cap(); }
    int count() { return Math.max(0, Math.min(SealGeometry.broodCount(seal.phase(), seal.fighters().size(), gear(), spews), cap() - live())); }

    /** Plans a spew from {@code mouth}: where each wing will take wing (over the fighter it will hunt), marked by arcs. */
    boolean plan(Vec3 mouth, int fill) {
        planned.clear(); plannedFor.clear();
        var people = seal.fighters();
        int n = count();
        if (n <= 0 || people.isEmpty()) return false;
        for (int i = 0; i < n; i++) {
            ServerPlayer p = people.get(Math.floorMod(serial + i, people.size()));
            Vec3 to = place(p, serial + i);
            planned.add(to); plannedFor.add(p);
            SetPiecePayload.sendSeeded(seal.e.level, Piece.END_BROOD, mouth, to, 1, seal.dragon(), 0, seed(SPEW, fill));
        }
        return true;
    }
    /** Where the {@code n}th wing takes its place: on its circle over its fighter, the circle's points spread by the golden angle. */
    private Vec3 place(ServerPlayer p, int n) {
        double angle = n * 2.39996 + seal.e.clock * .01;
        Vec3 centre = p.position();
        double over = Math.max(seal.ground(centre.x, centre.z) + SealGeometry.WING_HEIGHT, centre.y + 6);
        return new Vec3(centre.x + Math.cos(angle) * SealGeometry.WING_ORBIT, over, centre.z + Math.sin(angle) * SealGeometry.WING_ORBIT);
    }
    /** One wing leaves {@code from} for {@code to}, to hunt {@code p}. */
    private boolean hatch(Vec3 from, Vec3 to, ServerPlayer p, int index) {
        Riftwing wing = com.jayptucker.heroesevolved.registry.ModEntities.RIFTWING.get().create(seal.e.level);
        if (wing == null) return false;
        // A boss's brood pays no Mastery and rolls no gift of its own (GiftedMobs.FOLLOWER).
        wing.getPersistentData().putBoolean(GiftedMobs.FOLLOWER, true);
        wing.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        wing.launch(from, to, index, p);
        if (!seal.e.level.addFreshEntity(wing)) return false;
        wings.add(wing);
        return true;
    }
    /** The spew lands: each planned wing leaves the jaw for its place. */
    void spew(Vec3 mouth) {
        int before = live();
        for (int i = 0; i < planned.size(); i++) hatch(mouth, planned.get(i), plannedFor.get(i), before + i);
        serial += planned.size();
        planned.clear(); plannedFor.clear();
        spews++;
        nextSpew = seal.e.clock + SealGeometry.broodCooldown(seal.phase(), spews);
        nextShed = seal.e.clock + SealGeometry.shedEvery(seal.phase(), Math.max(1, seal.fighters().size()));
        seal.e.level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.PHANTOM_FLAP, SoundSource.HOSTILE, 5, .5F);
        seal.e.level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.HOSTILE, 5, .55F);
        CameraShakePayload.sendAround(seal.e.level, mouth, 60, .14F, 8);
    }
    /**
     * Each server tick: once it has spewed, it sheds one wing from a wingtip every {@link SealGeometry#shedEvery} ticks
     * while it fights freely (never held still, turning, crashed, or with the sky full), so the brood keeps growing
     * between spews. The wing's launch arc and its first circle before diving are its warning, as a spew's are.
     */
    void tick() {
        live();
        if (nextShed < 0 || seal.e.clock < nextShed) return;
        if (!seal.fighting() || seal.e.still || seal.e.transition > 0 || seal.crash > 0) return;
        var people = seal.fighters();
        if (people.isEmpty()) return;
        nextShed = seal.e.clock + SealGeometry.shedEvery(seal.phase(), people.size());
        if (live() < cap()) shed(people);
    }
    /** One wing tears loose from a wingtip, the two wings in turn. */
    private void shed(List<ServerPlayer> people) {
        var d = seal.dragon();
        Vec3 tip = null;
        int side = 0;
        for (var part : d.getSubEntities()) if ("wing".equals(part.name) && side++ == Math.floorMod(shed, 2)) tip = part.getBoundingBox().getCenter();
        if (tip == null) tip = SealGeometry.chest(d);
        ServerPlayer p = people.get(Math.floorMod(serial, people.size()));
        Vec3 to = place(p, serial);
        if (!hatch(tip, to, p, live())) return;
        serial++; shed++;
        SetPiecePayload.sendSeeded(seal.e.level, Piece.END_BROOD, tip, to, 1, d, 0, seed(SPEW, 0));
        seal.e.level.playSound(null, tip.x, tip.y, tip.z, SoundEvents.PHANTOM_FLAP, SoundSource.HOSTILE, 4, .6F);
        seal.e.level.playSound(null, tip.x, tip.y, tip.z, SoundEvents.PHANTOM_AMBIENT, SoundSource.HOSTILE, 3, .5F);
    }
    /** A cancelled spew leaves nothing planned (its arcs fade on their own). */
    void cancel() { planned.clear(); plannedFor.clear(); }

    /** The fighter a wing hunts: its own if still fighting, or the next by its place in the brood. */
    ServerPlayer fighterFor(Riftwing wing) {
        var people = seal.fighters();
        return people.isEmpty() ? null : people.get(Math.floorMod(wing.index, people.size()));
    }
    /** Only so many dive at once: the rest wait their turn. */
    boolean mayDive(Riftwing wing) {
        int diving = 0;
        for (Riftwing w : wings) if (w != wing && w.isAlive() && (w.state() == Riftwing.State.DIVE || w.state() == Riftwing.State.STALL)) diving++;
        return diving < SealGeometry.divers(seal.fighters().size(), seal.phase());
    }
    /** A wing that lived long enough reached its jaw: it mends the Dragon (never past the top of its phase). */
    void home(Riftwing wing) {
        var d = seal.dragon();
        seal.mendBy(d.getMaxHealth() * SealGeometry.MEND_SHARE);
        mended++;
        Vec3 head = d.head.getBoundingBox().getCenter();
        SetPiecePayload.sendSeeded(seal.e.level, Piece.END_BROOD, head, wing.position(), 1, d, 0, seed(MEND, 0));
        seal.e.level.playSound(null, head.x, head.y, head.z, SoundEvents.PHANTOM_BITE, SoundSource.HOSTILE, 3, .5F);
        seal.e.level.playSound(null, head.x, head.y, head.z, SoundEvents.ENDER_DRAGON_AMBIENT, SoundSource.HOSTILE, 3, .8F);
        wings.remove(wing);
        wing.discard();
    }
    /** The fight is over (or reset): every wing falls apart. */
    void clear() {
        for (Riftwing wing : List.copyOf(wings)) if (!wing.isRemoved()) wing.crumble();
        wings.clear(); cancel();
    }
    /** Spews at once, with no windup (the admin console's button). */
    String spewNow() {
        var d = seal.dragon();
        if (d == null) return "No Dragon.";
        nextSpew = 0;
        Vec3 mouth = d.head.getBoundingBox().getCenter();
        if (!plan(mouth, 0)) return "The sky is full: " + live() + " / " + cap() + " Riftwings.";
        int n = planned.size();
        spew(mouth);
        return "It spews " + n + " Riftwing(s).";
    }
    String status() {
        int n = live();
        long seconds = Math.max(0, (nextSpew - seal.e.clock) / 20);
        return n + " / " + cap() + " Riftwings" + (mended > 0 ? " (" + mended + " flew home)" : "") + (seal.mends() ? "" : " (nothing feeds the Dragon: it can't mend)") + (n < cap() ? ", next spew " + (seconds == 0 ? "ready" : "in " + seconds + " s") : "")
                + (nextShed >= 0 ? ", sheds one every " + SealGeometry.shedEvery(seal.phase(), Math.max(1, seal.fighters().size())) / 20 + " s" : "") + ". ";
    }
}

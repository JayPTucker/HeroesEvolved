package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.ability.PowerResources;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.network.GrowthPayload;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.regeneration.Growth.Part;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * What they're made of. Five parts: a real wound opens the one it lands on ({@link #wound}), two seconds later it's shut and something
 * has grown there, and ten seconds after they were last hurt it drops off again. A growth guards all of them from what made it
 * ({@link #guard}) and is a blow of its own for the part it's on ({@code RegenMoves.blow}).
 *
 * <p>The pool is how many parts are grown out of how many there's room for, and eight real wounds fill the glow. Two keys together are
 * <b>Every Scar</b>: every part is everything, and then they're pink and new and nothing grows.</p>
 */
public final class Growths extends Reserve {
    public static final Growths GROWTHS = new Growths();
    /** Flags for the art. */
    public static final int DOWN = 0, PLANTED = 1, LAST = 2;

    /** One part of them, and its story. */
    public static final class Cell {
        /** What's on it (and what else, with Mixed Blessing), and what it's closing over. */
        public Growth kind, also, open;
        public long opened = -1000, grown = -1000;
        /** Small hurts, until they add up to one. */
        float small; long smallAt = -1000;
        /** Grown for somebody else (Scar Tissue): it stays while they're near. */
        UUID friend;
        public boolean has(Growth k) { return k != null && (kind == k || also == k); }
        void bare() { kind = also = null; friend = null; }
    }
    static final class Body {
        final Pool pool;
        final EnumMap<Part, Cell> cells = new EnumMap<>(Part.class);
        long hurt = -1000;
        /** The last thing that opened them, for the keys that ask: what, where, how much and who by. */
        Growth lastKind; Part lastPart = Part.BODY; float lastAmount; long lastAt = -1000; UUID lastBy;
        /** Which part a Brace has put in the way, and until when. */
        Part braced; long bracedUntil = -1000;
        /** Any blow is a real one, and the parts take turns, until this tick (Last One Standing, Unkillable). */
        long everything = -1000; int turn;
        long synced = Long.MIN_VALUE, syncedAt = -1000;
        Body(Pool pool) { this.pool = pool; for (Part part : Part.ALL) cells.put(part, new Cell()); }
    }
    private final Map<UUID, Body> bodies = new HashMap<>();

    private Growths() { super(ModAbilities.REGENERATION_ID); }

    @Override public boolean authorized(ServerPlayer p) { return super.authorized(p) && !EclipseService.arePowersSuppressed(p); }
    @Override public Pool pool(ServerPlayer p) { return body(p).pool; }
    Body body(ServerPlayer p) {
        Pool pool = super.pool(p);
        Body b = bodies.get(p.getUUID());
        if (b == null || b.pool != pool) { pool.amount = 0; bodies.put(p.getUUID(), b = new Body(pool)); }
        return b;
    }
    @Override public double capacity(ServerPlayer p) { return RegenGeometry.room(RegenMoves.level(p)); }
    @Override protected double income(ServerPlayer p, Pool pool) { return 0; }

    // ---- What's there
    public Cell cell(ServerPlayer p, Part part) { return body(p).cells.get(part); }
    /** How many parts have something on them. */
    public int grown(ServerPlayer p) { return !authorized(p) ? 0 : (int) body(p).cells.values().stream().filter(c -> c.kind != null).count(); }
    /** How many parts have this on them. During Every Scar, all of them do. */
    public int count(ServerPlayer p, Growth k) { return k == null || !authorized(p) ? 0 : surging(p) ? 5 : (int) body(p).cells.values().stream().filter(c -> c.has(k)).count(); }
    public boolean has(ServerPlayer p, Part part, Growth k) { return authorized(p) && (surging(p) || cell(p, part).has(k)); }
    /** What a blow with this part does. */
    public List<Growth> on(ServerPlayer p, Part part) {
        if (!authorized(p)) return List.of();
        if (surging(p)) return List.of(Growth.ALL);
        Cell c = cell(p, part);
        return c.kind == null ? List.of() : c.also == null ? List.of(c.kind) : List.of(c.kind, c.also);
    }
    /** The parts with something on them, newest first. */
    public List<Part> parts(ServerPlayer p) {
        if (!authorized(p)) return List.of();
        if (surging(p)) return List.of(Part.ALL);
        Body b = body(p);
        return b.cells.entrySet().stream().filter(e -> e.getValue().kind != null).sorted(Comparator.comparingLong(e -> -e.getValue().grown)).map(Map.Entry::getKey).toList();
    }
    public @Nullable Part newest(ServerPlayer p) { return parts(p).stream().findFirst().orElse(null); }
    /** Grown in the last four seconds. */
    public boolean fresh(ServerPlayer p, Part part) { return authorized(p) && cell(p, part).kind != null && now(p) - cell(p, part).grown < RegenGeometry.FRESH; }
    public boolean open(ServerPlayer p, Part part) { return authorized(p) && cell(p, part).open != null; }
    public boolean openAnywhere(ServerPlayer p) { for (Part part : Part.ALL) if (open(p, part)) return true; return false; }

    // ---- What it keeps out
    /** What's left of this kind of harm. Nothing at all with four parts of the same and Perfect Adaptation. */
    public float guard(ServerPlayer p, Growth k) {
        if (!authorized(p)) return 1;
        if (k == null) return spent(p) ? RegenGeometry.PINK_HURTS : 1;
        int same = count(p, k);
        if (same >= 4 && !surging(p) && RegenMoves.has(p, RegenSkills.PERFECT_ADAPTATION)) return 0;
        return RegenGeometry.guard(same) * (spent(p) ? RegenGeometry.PINK_HURTS : 1);
    }

    // ---- Open, closing, grown
    /** The part this came at: the side it came from, high or low, or whatever a Brace has put there. */
    Part partFor(ServerPlayer p, DamageSource s) {
        Body b = body(p);
        if (b.braced != null && now(p) <= b.bracedUntil && whole(p, b.braced)) return b.braced;
        if (s.is(net.minecraft.tags.DamageTypeTags.IS_FALL)) return any(p, p.getRandom().nextBoolean() ? Part.RIGHT_LEG : Part.LEFT_LEG);
        if (s.is(net.minecraft.world.damagesource.DamageTypes.HOT_FLOOR) || s.is(net.minecraft.world.damagesource.DamageTypes.CAMPFIRE)) return any(p, p.getRandom().nextBoolean() ? Part.RIGHT_LEG : Part.LEFT_LEG);
        Entity by = s.getDirectEntity();
        Vec3 from = by != null && by != p ? by.position().add(0, by instanceof LivingEntity ? by.getBbHeight() * .7 : 0, 0) : s.getSourcePosition();
        if (from == null || s.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)) return any(p, Part.ALL[p.getRandom().nextInt(5)]);
        Vec3 forward = Vec3.directionFromRotation(0, p.yBodyRot), to = from.subtract(p.position());
        double side = to.multiply(1, 0, 1).lengthSqr() < 1e-4 ? 0 : to.multiply(1, 0, 1).normalize().dot(new Vec3(-forward.z, 0, forward.x));
        if (to.y < .7) return any(p, side >= 0 ? Part.RIGHT_LEG : Part.LEFT_LEG);
        return Math.abs(side) < .3 ? Part.BODY : any(p, side > 0 ? Part.RIGHT_ARM : Part.LEFT_ARM);
    }
    private static boolean whole(ServerPlayer p, Part part) { return part.limb() == null || !BodyService.missing(p, part.limb()); }
    private static Part any(ServerPlayer p, Part part) { return whole(p, part) ? part : whole(p, part.other()) ? part.other() : Part.BODY; }
    /** A Brace has put this in the way. */
    void brace(ServerPlayer p, Part part, int ticks) { Body b = body(p); b.braced = part; b.bracedUntil = now(p) + ticks; }
    void everything(ServerPlayer p, int ticks) { body(p).everything = ticks == 0 ? -1000 : Math.max(body(p).everything, now(p) + ticks); }

    /** Something hurt them there, this much. Three opens the part; less adds up until it's three. */
    void wound(ServerPlayer p, Growth k, Part part, float amount, @Nullable LivingEntity by) {
        if (k == null || amount <= 0 || !authorized(p)) return;
        Body b = body(p);
        long now = now(p);
        b.lastKind = k; b.lastPart = part; b.lastAmount = amount; b.lastAt = now; b.lastBy = by == null ? null : by.getUUID();
        boolean all = now < b.everything;
        if (all) { part = Part.ALL[b.turn++ % 5]; if (!whole(p, part)) part = Part.BODY; }
        Cell c = b.cells.get(part);
        if (!all && amount < RegenGeometry.REAL) {
            if (now - c.smallAt > RegenGeometry.SHEDS) c.small = 0;
            c.smallAt = now;
            c.small += amount;
            if (c.small < RegenGeometry.REAL) return;
        }
        c.small = 0;
        b.hurt = now;
        if (by != null) glow(p, 1.0 / RegenGeometry.GLOWS);
        if (spent(p) || surging(p)) return;
        open(p, part, k);
        if (RegenMoves.has(p, RegenSkills.BELT_AND_BRACES)) open(p, any(p, part.other()), k);
        sync(p, true);
        tell(p, false);
    }
    void open(ServerPlayer p, Part part, Growth k) {
        Cell c = cell(p, part);
        if (c.open == null) c.opened = now(p);
        c.open = k;
    }
    /** Shuts whatever's open, this instant. Returns how many. */
    int close(ServerPlayer p) {
        int n = 0;
        for (Part part : Part.ALL) if (cell(p, part).open != null) { grow(p, part, cell(p, part).open); n++; }
        if (n > 0) { sync(p, true); tell(p, false); }
        return n;
    }
    /** It's in. One more than there's room for, and the oldest falls off. */
    void grow(ServerPlayer p, Part part, Growth k) {
        if (k == null || !authorized(p) || spent(p) || surging(p)) return;
        Body b = body(p);
        Cell c = b.cells.get(part);
        c.open = null;
        c.also = c.kind != null && c.kind != k && RegenMoves.has(p, RegenSkills.MIXED_BLESSING) ? c.kind : c.also == k || !RegenMoves.has(p, RegenSkills.MIXED_BLESSING) ? null : c.also;
        c.kind = k;
        c.grown = now(p);
        b.hurt = Math.max(b.hurt, now(p) - RegenGeometry.CLOSES);
        // Alight, there's room on all of them.
        if (!Partners.burning(p)) fit(p, part);
        b.pool.amount = grown(p);
        RegenMoves.sound(p, p.position(), switch (k) { case CHAR -> SoundEvents.FIRE_EXTINGUISH; case PLATE -> SoundEvents.TURTLE_EGG_CRACK; case BONE -> SoundEvents.BONE_BLOCK_PLACE; case BARBS -> SoundEvents.SWEET_BERRY_BUSH_PLACE; case BITTER -> SoundEvents.HONEY_BLOCK_SLIDE; }, .7F, .8F);
    }
    /** What's on this part comes away, wherever it's going. Returns what it was. */
    @Nullable Growth take(ServerPlayer p, Part part) {
        if (surging(p)) return Growth.BONE;
        Cell c = cell(p, part);
        Growth k = c.kind;
        c.bare();
        changed(p);
        return k;
    }
    /** All of it, off. Returns how many parts had something on. */
    public int shed(ServerPlayer p) {
        int n = grown(p);
        for (Cell c : body(p).cells.values()) c.bare();
        changed(p);
        return n;
    }
    /** An arm that's come off takes everything on it with it. */
    void lost(ServerPlayer p, BodyService.Limb limb) {
        if (!authorized(p)) return;
        Cell c = cell(p, Part.ALL[limb.ordinal()]);
        c.bare(); c.open = null; c.small = 0;
        changed(p);
    }
    /** Grown for somebody else: it stays while they're about. */
    void mark(ServerPlayer p, Part part, LivingEntity friend) { cell(p, part).friend = friend.getUUID(); }
    /** Whatever's happening to them, nothing on them sheds while it does. */
    void stay(ServerPlayer p) { body(p).hurt = Math.max(body(p).hurt, now(p) - 20); }
    /** Tells everyone near, whether or not it's changed. */
    void told(ServerPlayer p) { if (authorized(p)) tell(p, true); }
    /** This from head to foot, for as long as they're alight, however many parts they've room on by themselves. */
    void allOver(ServerPlayer p, Growth k) {
        for (Part part : Part.ALL) grow(p, part, k);
        for (Part part : Part.ALL) if (authorized(p) && !spent(p) && !surging(p) && cell(p, part).kind == null) { cell(p, part).kind = k; cell(p, part).grown = now(p); }
        changed(p);
        told(p);
    }
    /** That's over: what there's no room for comes away, the oldest first. */
    void fits(ServerPlayer p) { if (authorized(p) && !surging(p)) { fit(p, Part.BODY); changed(p); } }
    private void fit(ServerPlayer p, Part keep) {
        int room = (int) capacity(p);
        while (grown(p) > room) body(p).cells.entrySet().stream().filter(e -> e.getValue().kind != null && e.getKey() != keep)
                .min(Comparator.comparingLong(e -> e.getValue().grown)).ifPresent(e -> e.getValue().bare());
    }
    private void changed(ServerPlayer p) { body(p).pool.amount = grown(p); sync(p, true); tell(p, false); }

    // ---- Every Scar
    @Override protected int safeTicks(ServerPlayer p) { return RegenGeometry.SCARS; }
    @Override protected int spentTicks(ServerPlayer p, int held) { return RegenGeometry.PINK + Math.max(0, held - RegenGeometry.SCARS); }
    /** Nothing about it makes a move stronger: having all of them does that. */
    @Override public double strength(ServerPlayer p) { return 1; }
    @Override protected void surgeStarted(ServerPlayer p, Pool pool) {
        RegenMoves.pose(p, com.jayptucker.heroesevolved.ability.ArmPose.REGEN_HARDEN, 20);
        RegenMoves.show(p, Piece.REGEN_THUMP, p.position(), p.position(), 4, p);
        RegenMoves.sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1.8F, .6F);
        RegenMoves.sound(p, p.position(), SoundEvents.BONE_BLOCK_BREAK, 1.4F, .5F);
        RegenMoves.say(p, "regen.heroesevolved.every_scar");
        size(p, true);
        tell(p, true);
    }
    @Override protected void surged(ServerPlayer p, Pool pool, int over) {
        if (over == 1) RegenMoves.say(p, "regen.heroesevolved.every_scar_long");
        if ((now(p) - pool.surgeAt) % 20 == 10) RegenMoves.sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1, over > 0 ? 1.2F : .8F);
        if (over >= RegenGeometry.SCARS) endSurge(p);
    }
    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) {
        for (Cell c : body(p).cells.values()) { c.bare(); c.open = null; c.small = 0; }
        pool.amount = 0;
        size(p, false);
        tell(p, true);
        if (!p.isAlive()) return;
        RegenMoves.sound(p, p.position(), SoundEvents.BONE_BLOCK_BREAK, 1.2F, 1.2F);
        RegenMoves.pose(p, com.jayptucker.heroesevolved.ability.ArmPose.REGEN_MEND, 14);
        RegenMoves.say(p, "regen.heroesevolved.pink", spentTicks(p, held) / 20);
    }
    private static final net.minecraft.resources.ResourceLocation TALL = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID, "every_scar");
    /** Half a head taller, and no wider to walk through a door with: the reach is what they get for it. */
    private static void size(ServerPlayer p, boolean on) {
        var reach = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE);
        if (reach == null) return;
        reach.removeModifier(TALL);
        if (on) reach.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(TALL, .5, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
    }

    // ---- Each tick
    @Override public void tick(MinecraftServer server) {
        super.tick(server);
        for (Pool pool : pools()) {
            ServerPlayer p = pool.player;
            Body b = bodies.get(p.getUUID());
            if (b == null || b.pool != pool || !p.isAlive()) continue;
            long now = now(p);
            boolean changed = false;
            for (Part part : Part.ALL) {
                Cell c = b.cells.get(part);
                if (c.open != null && now - c.opened >= RegenGeometry.CLOSES && !BodyService.isDowned(p)) { grow(p, part, c.open); changed = true; }
            }
            int stays = RegenMoves.has(p, RegenSkills.CALLUS) ? RegenGeometry.CALLUS : RegenGeometry.SHEDS;
            // A body on the ground is hurt for as long as it's there.
            if (BodyService.isDowned(p) || now < b.everything) b.hurt = now;
            if (!pool.surging && now - b.hurt >= stays && now % 5 == 0) for (Part part : Part.ALL) {
                Cell c = b.cells.get(part);
                if (c.kind == null || c.friend != null && beside(p, c.friend)) continue;
                c.bare();
                changed = true;
                RegenMoves.sound(p, p.position(), SoundEvents.BONE_BLOCK_STEP, .6F, 1.3F);
            }
            if (changed) changed(p);
            tell(p, false);
        }
    }
    private static boolean beside(ServerPlayer p, UUID friend) {
        return p.serverLevel().getEntity(friend) instanceof LivingEntity f && f.isAlive() && f.distanceToSqr(p) <= RegenGeometry.NEAR_FRIEND * RegenGeometry.NEAR_FRIEND;
    }

    // ---- Telling everyone what they can see
    /** On change, and every five seconds for whoever has come into view. */
    private void tell(ServerPlayer p, boolean force) {
        Body b = body(p);
        long key = 7;
        for (Part part : Part.ALL) { Cell c = b.cells.get(part); key = key * 31 + code(c.kind); key = key * 31 + code(c.also); key = key * 31 + code(c.open); key = key * 1009 + (c.opened & 1023) + (c.grown & 1023) * 3; }
        long now = now(p);
        if (!force && key == b.synced && (now - b.syncedAt < 100 || grown(p) == 0 && !openAnywhere(p))) return;
        b.synced = key; b.syncedAt = now;
        send(p, payload(p));
    }
    static int code(Growth k) { return k == null ? 0 : k.ordinal() + 1; }
    public GrowthPayload payload(ServerPlayer p) {
        Body b = body(p);
        long now = now(p);
        int[] kinds = new int[5], opened = new int[5], grown = new int[5];
        for (Part part : Part.ALL) {
            Cell c = b.cells.get(part);
            int i = part.ordinal();
            kinds[i] = code(c.kind) | code(c.also) << 3 | code(c.open) << 6;
            if (part.arm() && RegenMoves.level(p) >= 6 && has(p, part, Growth.BARBS)) kinds[0] |= SeenGrowths.CLIMBS;
            opened[i] = (int) Math.min(10000, now - c.opened);
            grown[i] = (int) Math.min(10000, now - c.grown);
        }
        return new GrowthPayload(p.getId(), kinds, opened, grown);
    }
    private static void send(ServerPlayer p, GrowthPayload payload) {
        if (p.connection == null) return;
        try { PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, payload); } catch (RuntimeException ignored) { /* A test's player has nobody watching. */ }
    }

    @Override protected int flags(ServerPlayer p) { return (BodyService.isDowned(p) ? 1 << DOWN : 0) | (RegenMoves.planted(p) ? 1 << PLANTED : 0) | (now(p) < body(p).everything ? 1 << LAST : 0); }
    @Override public void forget(ServerPlayer p) {
        if (bodies.remove(p.getUUID()) != null) { size(p, false); send(p, new GrowthPayload(p.getId(), new int[5], new int[5], new int[5])); }
        super.forget(p);
    }
    @Override public void clear() { super.clear(); bodies.clear(); }

    /** Everything they've got on them, for whoever's given a piece of it. */
    List<Growth> kinds(ServerPlayer p) {
        if (surging(p)) return List.of(Growth.ALL);
        List<Growth> out = new ArrayList<>();
        for (Part part : parts(p)) for (Growth k : on(p, part)) if (!out.contains(k)) out.add(k);
        return out;
    }
}

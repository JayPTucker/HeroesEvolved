package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.network.PartsPayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.shapeshift.PartKind.Slot;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftTraits.Trait;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * The parts of other creatures somebody's wearing, and since when. A part is grown for one move and gone again ({@link #grow}), or kept
 * ({@link #keep}); there's room for one, two or three at once by Level, and one more than that sends the oldest back. For a second after
 * it's grown it's <b>fresh</b>, and hits half as hard again. Two from one creature, and its kind take them for a cousin; three, and they
 * have its size and its nature, and what that costs.
 *
 * <p>The glow fills with fresh blows. Two keys together are <b>Menagerie</b>: every press is a different creature, and then they're a
 * chicken. A friend can be lent a part ({@link #lend}), so there's a {@link Body} for anybody who's got one on.</p>
 */
public final class Parts extends Reserve {
    public static final Parts PARTS = new Parts();
    /** What everyone's told besides the parts: shut, the colour of the ground, both arms, small, on four legs, all of it (Apex Form), wings, a dragon's neck and head, a fish's tail. */
    public static final int SHUT = 1, BLEND = 2, BOTH = 4, SMALL = 8, FOUR = 16, ALL = 32, WINGS = 64, DRAGON = 128, TAIL = 256;

    /** One part, on them. */
    public static final class Worn {
        public final Slot slot;
        public final ShapeshiftForm form;
        public final PartKind kind;
        public final long since;
        public long until;
        public boolean kept, used;
        /** Somebody else's: it isn't one of the few there's room for, and it costs nothing. */
        public boolean lent;
        Worn(Slot slot, ShapeshiftForm form, PartKind kind, long since, long until) { this.slot = slot; this.form = form; this.kind = kind; this.since = since; this.until = until; }
    }
    static final class Body {
        final ServerPlayer p;
        final EnumMap<Slot, Worn> worn = new EnumMap<>(Slot.class);
        /** The places the last blows came from, for Natural Weapons. */
        final ArrayDeque<Slot> blows = new ArrayDeque<>();
        long blowAt = -1000;
        long all = -1000, both = -1000, four = -1000, small = -1000, shut = -1000, wings = -1000, dragon = -1000, fish = -1000, quiet = -1000, sized = -1000;
        BlockState blend; long blendUntil = -1000;
        Set<Trait> traits = Set.of();
        /** Which of the lasting changes are on them, so they're only touched when that's different. */
        int stands = -1; EntityType<?> whole;
        EntityType<?> last;
        double owed;
        long told = Long.MIN_VALUE, toldAt = -1000;
        Body(ServerPlayer p) { this.p = p; }
    }
    private final Map<UUID, Body> bodies = new HashMap<>();

    private Parts() { super(ModAbilities.SHAPESHIFTING_ID); }

    Body body(ServerPlayer p) {
        Body b = bodies.get(p.getUUID());
        if (b == null || b.p != p) bodies.put(p.getUUID(), b = new Body(p));
        return b;
    }
    private @Nullable Body peek(ServerPlayer p) { Body b = bodies.get(p.getUUID()); return b == null || b.p != p ? null : b; }
    @Override public Pool pool(ServerPlayer p) { boolean had = pools().stream().anyMatch(x -> x.player == p); Pool pool = super.pool(p); if (!had) pool.amount = 0; return pool; }
    @Override public double capacity(ServerPlayer p) { return PartGeometry.room(ShapeMoves.level(p)); }
    @Override protected double income(ServerPlayer p, Pool pool) { return 0; }

    // ---- What's there
    public @Nullable Worn worn(ServerPlayer p, Slot slot) {
        Body b = peek(p);
        if (b == null) return null;
        Worn w = b.worn.get(slot);
        if (w == null && now(p) < b.all) { ShapeshiftForm f = Bestiary.chosen(p, slot); return new Worn(slot, f, Bestiary.part(p, f, slot), b.all - ShapeshiftSkills.APEX_TICKS, b.all); }
        return w == null || now(p) >= w.until ? null : w;
    }
    public List<Worn> all(ServerPlayer p) {
        List<Worn> out = new ArrayList<>();
        for (Slot s : Slot.ALL) { Worn w = worn(p, s); if (w != null && w.kind != null) out.add(w); }
        return out;
    }
    public @Nullable PartKind kind(ServerPlayer p, Slot slot) { Worn w = worn(p, slot); return w == null ? null : w.kind; }
    public boolean has(ServerPlayer p, PartKind kind) { return kind(p, kind.slot) == kind; }
    public boolean kept(ServerPlayer p, Slot slot) { Worn w = worn(p, slot); return w != null && (w.kept || now(p) < body(p).all); }
    boolean keeps(ServerPlayer p, PartKind kind) { return has(p, kind) && kept(p, kind.slot); }

    /** It's just grown. With Ambush Shift, twice as long; and in the air, or behind them, until it's been used. */
    boolean fresh(ServerPlayer p, Worn w, @Nullable LivingEntity t) {
        if (surging(p)) return true;
        if (w == null || w.used) return false;
        boolean ambush = ShapeshiftSkills.has(p, ShapeshiftSkills.AMBUSH);
        if (now(p) - w.since < (ambush ? PartGeometry.AMBUSH : PartGeometry.FRESH)) return true;
        return ambush && (!p.onGround() || t != null && behind(p, t));
    }
    private static boolean behind(ServerPlayer p, LivingEntity t) {
        var way = p.position().subtract(t.position()).multiply(1, 0, 1);
        return way.lengthSqr() > 1e-4 && way.normalize().dot(net.minecraft.world.phys.Vec3.directionFromRotation(0, t.yBodyRot)) < -.3;
    }

    // ---- Changing
    /** Puts {@code form}'s part there for {@code ticks}, or a while longer on one that's there already. */
    @Nullable Worn grow(ServerPlayer p, Slot slot, @Nullable ShapeshiftForm form, int ticks) {
        if (form == null) return null;
        PartKind kind = Bestiary.part(p, form, slot);
        if (kind == null) return null;
        Body b = body(p);
        long now = now(p);
        Worn on = worn(p, slot);
        if (on != null && on.form.key().equals(form.key()) && !surging(p)) { if (!on.kept) on.until = Math.max(on.until, now + ticks); return on; }
        Worn w = new Worn(slot, form, kind, now, now + ticks);
        if (on != null && on.kept) { w.kept = true; w.until = Long.MAX_VALUE; }
        b.worn.put(slot, w);
        b.last = form.type();
        room(p, b, slot);
        ShapeshiftSuspicion.power(p);
        changed(p);
        ShapeMoves.sound(p, p.position(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), .8F, 1.3F);
        return w;
    }
    /** One more than there's room for, and the oldest goes back: one that's only passing first. */
    private void room(ServerPlayer p, Body b, Slot but) {
        if (surging(p) || now(p) < b.all) return;
        int room = (int) capacity(p);
        while (b.worn.values().stream().filter(w -> !w.lent && now(p) < w.until).count() > room) {
            Worn old = b.worn.values().stream().filter(w -> !w.lent && w.slot != but).min(Comparator.<Worn, Boolean>comparing(w -> w.kept).thenComparingLong(w -> w.since)).orElse(null);
            if (old == null) return;
            b.worn.remove(old.slot);
        }
        // Trophy Room: one boss at a time.
        Worn boss = b.worn.get(but);
        if (boss != null && Bestiary.trophy(p, boss.form.type())) b.worn.values().removeIf(w -> w.slot != but && Bestiary.trophy(p, w.form.type()));
    }
    /** They're holding the key: it stays. */
    void keep(ServerPlayer p, Slot slot) {
        Worn w = worn(p, slot);
        if (w == null || w.kept) return;
        w.kept = true; w.until = Long.MAX_VALUE;
        changed(p);
        ShapeMoves.say(p, "shapeshift.heroesevolved.kept_" + w.kind.key());
    }
    /** Back to their own. */
    boolean drop(ServerPlayer p, Slot slot) {
        Body b = peek(p);
        if (b == null || b.worn.remove(slot) == null) return false;
        changed(p);
        ShapeMoves.sound(p, p.position(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), .7F, .8F);
        return true;
    }
    void dropAll(ServerPlayer p) { Body b = peek(p); if (b != null) { b.worn.clear(); changed(p); } }
    /** For one strike of a fight: it isn't one of the few there's room for, it's never fresh, and it's never instead of a real one. */
    void flash(ServerPlayer p, Slot slot, ShapeshiftForm form, PartKind kind, int ticks) {
        Worn on = worn(p, slot);
        if (on != null && !on.lent || on != null && on.kept) return;
        // The blow's on the press, so it's most of the way there already.
        Worn w = new Worn(slot, form, kind, now(p) - 3, now(p) + ticks);
        w.lent = w.used = true;
        body(p).worn.put(slot, w);
        tell(p, false);
    }
    private static final ResourceLocation GROWS = id("part_grows");
    /** Bigger, or smaller, for a moment: the body and the box round it. */
    void size(ServerPlayer p, double by, int ticks) { body(p).sized = now(p) + ticks; set(p, Attributes.SCALE, GROWS, by, Operation.ADD_MULTIPLIED_BASE); p.refreshDimensions(); }
    /** One of somebody's, on a friend. */
    void lend(ServerPlayer to, ShapeshiftForm form, PartKind kind, int ticks) {
        Body b = body(to);
        Worn w = new Worn(kind.slot, form, kind, now(to), now(to) + ticks);
        w.lent = w.kept = true;
        b.worn.put(kind.slot, w);
        changed(to);
    }

    // ---- States of theirs the drawing has to know
    void both(ServerPlayer p, int ticks) { body(p).both = now(p) + ticks; tell(p, true); }
    void four(ServerPlayer p, int ticks) { body(p).four = ticks == 0 ? -1000 : now(p) + ticks; changed(p); }
    void small(ServerPlayer p, int ticks) { body(p).small = now(p) + ticks; tell(p, true); }
    /** Their own size again, at once: whatever they do next, it's them that does it. */
    void grown(ServerPlayer p) { if (small(p)) { body(p).small = -1000; size(p, 0, 1); tell(p, true); } }
    void shut(ServerPlayer p, int ticks) { body(p).shut = ticks == 0 ? -1000 : now(p) + ticks; tell(p, true); }
    void wings(ServerPlayer p, int ticks) { body(p).wings = ticks == 0 ? -1000 : now(p) + ticks; tell(p, true); }
    void dragon(ServerPlayer p, int ticks) { body(p).dragon = ticks == 0 ? -1000 : now(p) + ticks; tell(p, true); }
    void fish(ServerPlayer p, int ticks) { body(p).fish = ticks == 0 ? -1000 : now(p) + ticks; tell(p, true); }
    void quiet(ServerPlayer p, int ticks) { body(p).quiet = ticks == 0 ? -1000 : now(p) + ticks; }
    void everything(ServerPlayer p, int ticks) { body(p).all = ticks == 0 ? -1000 : now(p) + ticks; changed(p); }
    void blend(ServerPlayer p, @Nullable BlockState as, int ticks) { Body b = body(p); if (b.blend == as && b.blendUntil > now(p) == ticks > 0) { b.blendUntil = now(p) + ticks; return; } b.blend = as; b.blendUntil = now(p) + ticks; tell(p, true); }
    public boolean shut(ServerPlayer p) { Body b = peek(p); return b != null && now(p) < b.shut; }
    public boolean galloping(ServerPlayer p) { Body b = peek(p); return b != null && now(p) < b.four; }
    public boolean small(ServerPlayer p) { Body b = peek(p); return b != null && now(p) < b.small; }
    /** Nothing hears them, and plates and tripwires don't feel them. */
    public boolean quiet(ServerPlayer p) { Body b = peek(p); return b != null && now(p) < b.quiet; }
    /** The colour of whatever they're on. */
    public boolean blended(ServerPlayer p) { Body b = peek(p); return b != null && b.blend != null && now(p) < b.blendUntil; }
    boolean everything(ServerPlayer p) { Body b = peek(p); return b != null && now(p) < b.all; }

    // ---- Who takes them for whom
    /** How many of theirs came off this kind of creature. */
    int from(ServerPlayer p, String kin) {
        int n = 0;
        for (Worn w : all(p)) if (!w.lent && kin.equals(ShapeshiftForms.kin(ShapeshiftForms.example(p.serverLevel(), w.form.type())))) n++;
        return n;
    }
    /** Two of its own kind's parts, and it takes them for a cousin. */
    public boolean cousin(ServerPlayer p, LivingEntity mob) { return peek(p) != null && all(p).size() >= 2 && from(p, ShapeshiftForms.kin(mob)) >= 2; }
    /** Three from one creature: they're wearing it. */
    @Nullable EntityType<?> wearing(ServerPlayer p) {
        if (peek(p) == null || everything(p)) return null;
        List<Worn> on = all(p).stream().filter(w -> !w.lent).toList();
        for (Worn w : on) if (on.stream().filter(x -> x.form.type() == w.form.type()).count() >= 3) return w.form.type();
        return null;
    }
    /** What their parts can do that they can't. */
    public Set<Trait> traits(ServerPlayer p) { Body b = peek(p); return b == null ? Set.of() : b.traits; }
    private Set<Trait> traitsNow(ServerPlayer p) {
        if (ShapeshiftService.morphed(p)) return Set.of();
        EntityType<?> whole = wearing(p);
        if (whole != null) return ShapeshiftTraits.of(ShapeshiftForms.example(p.serverLevel(), whole));
        EnumSet<Trait> out = EnumSet.noneOf(Trait.class);
        for (Worn w : all(p)) if (w.kept && !w.lent) {
            Set<Trait> of = ShapeshiftTraits.of(ShapeshiftForms.example(p.serverLevel(), w.form.type()));
            for (Trait t : of) if (switch (t) {
                case NIGHT_EYES, GILLS, DEEP_BREATH -> w.slot == Slot.HEAD;
                case FIRE_PROOF -> w.slot == Slot.HIDE;
                case SWIM -> w.slot == Slot.LEGS;
                default -> false;
            }) out.add(t);
            if (w.kind == PartKind.JAWS) out.add(Trait.SCENT);
            if (w.kind == PartKind.EARS) out.add(Trait.VIBRATIONS);
        }
        return out;
    }

    // ---- The lasting changes
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, path); }
    private static final ResourceLocation RUN = id("part_run"), JUMP = id("part_jump"), STEP = id("part_step"), STEADY = id("part_steady"), SIZE = id("part_size"), FALLS = id("part_falls"), SWIMS = id("part_swims");
    /** Everything follows from what's on them: called whenever that's different, and once a tick for what only time changes. */
    private void changed(ServerPlayer p) {
        stands(p);
        if (authorized(p)) { pool(p).amount = Math.min(capacity(p), all(p).stream().filter(w -> !w.lent).count()); sync(p, true); }
        tell(p, false);
    }
    private void stands(ServerPlayer p) {
        Body b = body(p);
        Set<Trait> traits = traitsNow(p);
        if (!traits.equals(b.traits)) {
            if (!ShapeshiftService.morphed(p)) { ShapeshiftTraitService.end(p, b.traits); ShapeshiftTraitService.begin(p, traits); }
            b.traits = traits;
        }
        boolean legs = kept(p, Slot.LEGS), gallop = now(p) < b.four;
        PartKind on = kind(p, Slot.LEGS);
        int code = (legs && on != null ? on.ordinal() + 1 : 0) | (gallop ? 32 : 0) | (keeps(p, PartKind.SHELL) ? 64 : 0) | (keeps(p, PartKind.JELLY) ? 128 : 0) | (tail(p) ? 256 : 0);
        EntityType<?> whole = ShapeshiftService.morphed(p) ? null : wearing(p);
        if (code == b.stands && whole == b.whole) return;
        b.stands = code; b.whole = whole;
        set(p, Attributes.MOVEMENT_SPEED, RUN, gallop ? PartGeometry.GALLOPS : legs && on == PartKind.HOOVES ? PartGeometry.HOOVES : 0, Operation.ADD_MULTIPLIED_BASE);
        set(p, Attributes.JUMP_STRENGTH, JUMP, legs && on == PartKind.SPRINGS ? PartGeometry.SPRINGS_JUMP : 0, Operation.ADD_VALUE);
        set(p, Attributes.STEP_HEIGHT, STEP, gallop || legs && on == PartKind.HOOVES ? .65 : 0, Operation.ADD_VALUE);
        set(p, Attributes.KNOCKBACK_RESISTANCE, STEADY, keeps(p, PartKind.SHELL) ? 1 : 0, Operation.ADD_VALUE);
        set(p, Attributes.SAFE_FALL_DISTANCE, FALLS, legs && on == PartKind.SPRINGS || keeps(p, PartKind.JELLY) ? 100 : 0, Operation.ADD_VALUE);
        set(p, Attributes.WATER_MOVEMENT_EFFICIENCY, SWIMS, tail(p) ? 1 : 0, Operation.ADD_VALUE);
        double tall = 0;
        if (whole != null) { LivingEntity e = ShapeshiftForms.example(p.serverLevel(), whole); if (e != null) tall = Math.clamp(e.getBbHeight() / 1.8, .55, 1.5) - 1; }
        set(p, Attributes.SCALE, SIZE, tall, Operation.ADD_MULTIPLIED_BASE);
        p.refreshDimensions();
    }
    /** Under water, from Level 10, their legs are a tail without being asked. */
    boolean tail(ServerPlayer p) { return authorized(p) && ShapeMoves.level(p) >= 10 && p.isUnderWater() && !ShapeshiftService.morphed(p); }
    private static void set(ServerPlayer p, Holder<Attribute> what, ResourceLocation id, double much, Operation op) {
        var at = p.getAttribute(what);
        if (at == null) return;
        at.removeModifier(id);
        if (Math.abs(much) > 1e-6) at.addTransientModifier(new AttributeModifier(id, much, op));
    }

    // ---- Menagerie
    @Override protected int safeTicks(ServerPlayer p) { return PartGeometry.MENAGERIE; }
    @Override protected int spentTicks(ServerPlayer p, int held) { return PartGeometry.CHICKEN + Math.max(0, held - PartGeometry.MENAGERIE); }
    /** Nothing about it makes a move stronger: it's that every one of them's fresh. */
    @Override public double strength(ServerPlayer p) { return 1; }
    @Override protected void surgeStarted(ServerPlayer p, Pool pool) {
        ShapeMoves.pose(p, ArmPose.SHIFT_MENAGERIE, 20);
        ShapeMoves.show(p, com.jayptucker.heroesevolved.styles.Piece.SHIFT_HERD, p.position(), p.position(), 3, p);
        ShapeMoves.sound(p, p.position(), SoundEvents.RAVAGER_ROAR, .8F, 1.4F);
        ShapeMoves.sound(p, p.position(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.2F, .6F);
        ShapeMoves.say(p, "shapeshift.heroesevolved.menagerie");
    }
    @Override protected void surged(ServerPlayer p, Pool pool, int over) {
        if (over == 1) ShapeMoves.say(p, "shapeshift.heroesevolved.menagerie_long");
        if (over >= PartGeometry.MENAGERIE) endSurge(p);
    }
    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) {
        dropAll(p);
        pool.amount = 0;
        if (!p.isAlive()) return;
        ShapeMoves.say(p, "shapeshift.heroesevolved.chicken", spentTicks(p, held) / 20);
        ShapeshiftService.chicken(p);
    }
    /** Whose part to use now: during Menagerie whoever's best for this one, and never the same creature twice running. */
    ShapeshiftForm pick(ServerPlayer p, Slot slot, @Nullable LivingEntity t) {
        if (!surging(p)) return Bestiary.chosen(p, slot);
        Body b = body(p);
        List<ShapeshiftForm> all = Bestiary.having(p, slot);
        PartKind want = suits(p, slot, t);
        List<ShapeshiftForm> best = all.stream().filter(f -> f.type() != b.last && Bestiary.part(p, f, slot) == want).toList();
        if (best.isEmpty()) best = all.stream().filter(f -> f.type() != b.last).toList();
        if (best.isEmpty()) return Bestiary.chosen(p, slot);
        return best.get(p.getRandom().nextInt(best.size()));
    }
    /** A shield wants a claw, somebody far off a tentacle, a crowd spines. */
    private static PartKind suits(ServerPlayer p, Slot slot, @Nullable LivingEntity t) {
        boolean far = t != null && t.distanceTo(p) > PartGeometry.ARM, crowd = ShapeMoves.foes(p, p.position().add(0, 1, 0), 4).size() >= 3;
        return switch (slot) {
            case ARM -> far ? PartKind.TENTACLE : t != null && (t.isBlocking() || t.getArmorValue() >= 8) ? PartKind.CLAW : PartKind.CLUB;
            case LEGS -> crowd ? PartKind.HOOVES : PartKind.SPRINGS;
            case HIDE -> crowd ? PartKind.SPINES : PartKind.SHELL;
            case HEAD -> crowd ? PartKind.HORNS : PartKind.JAWS;
        };
    }

    // ---- Each tick
    @Override public void tick(MinecraftServer server) {
        super.tick(server);
        if (server.getTickCount() % 20 == 0) for (ServerPlayer p : server.getPlayerList().getPlayers()) if (authorized(p)) body(p);
        for (Body b : List.copyOf(bodies.values())) {
            ServerPlayer p = b.p;
            if (p.isRemoved() || !p.isAlive()) { gone(p); continue; }
            long now = now(p);
            boolean mine = authorized(p);
            // Whatever switches a power off puts them back as they were; a friend's still got what they were lent.
            boolean changed = b.worn.values().removeIf(w -> now >= w.until || !w.lent && !mine);
            if (!mine && (b.all > now || b.four > now)) { b.all = b.four = -1000; changed = true; }
            if (mine && now % 20 == 0 && !surging(p) && now >= b.all) {
                b.owed += PartGeometry.KEEPS * b.worn.values().stream().filter(w -> w.kept && !w.lent).count();
                if (b.owed >= 1) {
                    b.owed -= 1;
                    if (!OverexertionService.drain(p, 1)) { changed |= b.worn.values().removeIf(w -> w.kept && !w.lent); ShapeMoves.say(p, "shapeshift.heroesevolved.worn_out"); }
                }
            }
            if (b.sized > 0 && now >= b.sized) { b.sized = -1000; set(p, Attributes.SCALE, GROWS, 0, Operation.ADD_VALUE); p.refreshDimensions(); }
            if (!ShapeshiftService.morphed(p)) ShapeshiftTraitService.tick(p, b.traits, now);
            if (mine) Partners.tick(p, now);
            if (changed) changed(p); else { if (now % 5 == 0) stands(p); tell(p, false); }
            if (b.worn.isEmpty() && !mine && now - b.toldAt > 100) bodies.remove(p.getUUID());
        }
    }

    // ---- Telling everyone what they can see
    private void tell(ServerPlayer p, boolean force) {
        Body b = body(p);
        PartsPayload v = payload(p);
        long key = v.flags() * 31L + v.block();
        for (PartsPayload.Seen s : v.parts()) key = key * 1000003 + s.slot() * 97L + s.kind() * 13L + s.form().hashCode() + (now(p) - s.age()) * 7 + (s.kept() ? 1 : 0);
        long now = now(p);
        if (!force && key == b.told && (now - b.toldAt < 100 || v.parts().isEmpty() && v.flags() == 0)) return;
        b.told = key; b.toldAt = now;
        send(p, v);
    }
    public PartsPayload payload(ServerPlayer p) {
        Body b = body(p);
        long now = now(p);
        int flags = (now < b.shut ? SHUT : 0) | (blended(p) ? BLEND : 0) | (now < b.both ? BOTH : 0) | (now < b.small ? SMALL : 0) | (now < b.four ? FOUR : 0) | (now < b.all ? ALL | BOTH : 0) | (now < b.wings ? WINGS : 0) | (now < b.dragon ? DRAGON : 0) | (now < b.fish || tail(p) ? TAIL : 0);
        List<PartsPayload.Seen> parts = new ArrayList<>();
        for (Worn w : all(p)) parts.add(new PartsPayload.Seen(w.slot.ordinal(), w.kind.ordinal(), w.form, (int) Math.min(10000, now - w.since), w.until == Long.MAX_VALUE ? -1 : (int) Math.min(10000, w.until - now), w.kept));
        return new PartsPayload(p.getId(), flags, blended(p) ? Block.getId(b.blend) : -1, parts);
    }
    private static void send(ServerPlayer p, PartsPayload v) {
        if (p.connection == null) return;
        try { PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, v); } catch (RuntimeException ignored) { /* A test's player has nobody watching. */ }
    }
    @Override protected int flags(ServerPlayer p) { return surging(p) ? 1 : 0; }

    private void gone(ServerPlayer p) {
        Body b = bodies.get(p.getUUID());
        if (b == null || b.p != p) return;
        b.worn.clear();
        set(p, Attributes.SCALE, GROWS, 0, Operation.ADD_VALUE);
        b.all = b.four = b.shut = b.small = b.wings = b.dragon = b.fish = b.both = b.quiet = b.blendUntil = -1000;
        stands(p);
        bodies.remove(p.getUUID());
        send(p, new PartsPayload(p.getId(), 0, -1, List.of()));
    }
    @Override public void forget(ServerPlayer p) { gone(p); super.forget(p); }
    @Override public void clear() { super.clear(); bodies.clear(); }
    /** The shape under them has changed: what's from a part and what's from a shape has to be told apart again. */
    void morphed(ServerPlayer p) { Body b = peek(p); if (b == null) return; b.stands = -1; stands(p); }
    static boolean owns(ServerPlayer p) { return NewPowers.wields(p, ModAbilities.SHAPESHIFTING_ID); }
}
